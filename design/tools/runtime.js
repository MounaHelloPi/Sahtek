/* Mini-moteur pour exécuter les maquettes .dc.html hors de l'éditeur (Claude Design).
   Il ne gère que ce que Main.dc.html utilise : {{ chemin.pointé }}, <sc-if>, <sc-for>,
   gestionnaires onClick/onInput/…, setState, componentDidMount, renderVals(). */
(function () {
  var EVENTS = { onclick: "click", oninput: "input", onkeydown: "keydown", onpointerdown: "pointerdown", onfocus: "focus", onscroll: "scroll" };
  var BIND = /\{\{\s*([^}]*?)\s*\}\}/g;

  function lookup(path, scope, vals) {
    if (path === "true") return true;
    if (path === "false") return false;
    var parts = path.split("."), v;
    if (Object.prototype.hasOwnProperty.call(scope, parts[0])) v = scope[parts[0]]; else v = vals[parts[0]];
    for (var i = 1; i < parts.length && v != null; i++) v = v[parts[i]];
    return v;
  }
  function single(str) { var m = /^\{\{\s*([^}]*?)\s*\}\}$/.exec(str); return m ? m[1] : null; }
  function interp(str, scope, vals) {
    return str.replace(BIND, function (_, p) { var v = lookup(p, scope, vals); return v == null ? "" : String(v); });
  }
  function wire(el) {
    if (!el._h) return;
    el._l = el._l || {};
    Object.keys(el._h).forEach(function (t) {
      if (el._l[t]) return;
      el._l[t] = true;
      el.addEventListener(t, function (e) { var f = el._h && el._h[t]; if (f) f.call(el, e); });
    });
  }

  function build(node, scope, vals, out) {
    if (node.nodeType === 3) { out.appendChild(document.createTextNode(interp(node.nodeValue, scope, vals))); return; }
    if (node.nodeType !== 1) return;
    var name = node.localName;
    if (name === "sc-if") {
      var c = single(node.getAttribute("value") || "");
      if (c != null && lookup(c, scope, vals)) kids(node, scope, vals, out);
      return;
    }
    if (name === "sc-for") {
      var list = lookup(single(node.getAttribute("list")) || "", scope, vals) || [], as = node.getAttribute("as");
      for (var i = 0; i < list.length; i++) {
        var s = Object.assign({}, scope); s[as] = list[i]; kids(node, s, vals, out);
      }
      return;
    }
    var el = document.createElementNS(node.namespaceURI, node.localName);
    for (var a = 0; a < node.attributes.length; a++) {
      var at = node.attributes[a], an = at.name;
      if (an.indexOf("hint-placeholder") === 0) continue;
      var key = EVENTS[an.toLowerCase()];
      if (key) {
        var p = single(at.value), f = p ? lookup(p, scope, vals) : null;
        if (typeof f === "function") { el._h = el._h || {}; el._h[key] = f; }
        continue;
      }
      var sp = single(at.value);
      if (sp != null) {
        var v = lookup(sp, scope, vals);
        if (typeof v === "boolean" && !/^(aria-|data-)/.test(an)) { if (v) el.setAttribute(an, ""); continue; }
        if (v == null) { if (/^(aria-|data-)/.test(an)) continue; v = ""; }
        el.setAttribute(an, String(v));
      } else el.setAttribute(an, interp(at.value, scope, vals));
    }
    kids(node, scope, vals, el);
    wire(el);
    out.appendChild(el);
  }
  function kids(node, scope, vals, out) { for (var c = node.firstChild; c; c = c.nextSibling) build(c, scope, vals, out); }

  function same(a, b) { return a.nodeType === b.nodeType && a.nodeName === b.nodeName && a.namespaceURI === b.namespaceURI; }
  function patch(o, n) {
    if (o.nodeType === 3) { if (o.nodeValue !== n.nodeValue) o.nodeValue = n.nodeValue; return; }
    var i, at;
    for (i = o.attributes.length - 1; i >= 0; i--) { at = o.attributes[i]; if (!n.hasAttribute(at.name)) o.removeAttribute(at.name); }
    for (i = 0; i < n.attributes.length; i++) { at = n.attributes[i]; if (o.getAttribute(at.name) !== at.value) o.setAttribute(at.name, at.value); }
    o._h = n._h; wire(o);
    var tag = o.localName;
    if (tag === "textarea") return;
    if (tag === "input" && n.hasAttribute("value") && o.value !== n.getAttribute("value")) o.value = n.getAttribute("value");
    morph(o, n);
  }
  function morph(o, n) {
    var oc = o.firstChild, nc = n.firstChild;
    while (nc) {
      var next = nc.nextSibling;
      if (!oc) o.appendChild(nc);
      else if (same(oc, nc)) { patch(oc, nc); oc = oc.nextSibling; }
      else { var after = oc.nextSibling; o.replaceChild(nc, oc); oc = after; }
      nc = next;
    }
    while (oc) { var nx = oc.nextSibling; o.removeChild(oc); oc = nx; }
  }

  function DCLogic(props) { this.props = props || {}; this.state = {}; }
  DCLogic.prototype.setState = function (p, cb) {
    var patchObj = typeof p === "function" ? p(this.state, this.props) : p;
    this.state = Object.assign({}, this.state, patchObj);
    this.__render();
    if (cb) cb();
  };

  window.DCLogic = DCLogic;
  window.DCMount = function (opts) {
    var Cls = new Function("DCLogic", opts.logic + "\nreturn Component;")(DCLogic);
    var inst = new Cls(opts.props), root = opts.root, busy = false, again = false;
    var tpl = document.createElement("template"); tpl.innerHTML = opts.template;
    inst.__render = function () {
      if (busy) { again = true; return; }
      busy = true;
      do {
        again = false;
        var out = document.createElement("div"), vals = inst.renderVals();
        for (var c = tpl.content.firstChild; c; c = c.nextSibling) build(c, {}, vals, out);
        morph(root, out);
      } while (again);
      busy = false;
    };
    inst.__render();
    if (inst.componentDidMount) inst.componentDidMount();
    return inst;
  };
})();
