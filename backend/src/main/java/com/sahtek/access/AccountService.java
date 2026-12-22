package com.sahtek.access;

import com.sahtek.journal.EventJournal;
import com.sahtek.journal.EventTypes;
import java.sql.Timestamp;
import java.text.Normalizer;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Comptes du backoffice : connexion par prénom et code personnel, blocage après des codes faux, gestion des rôles.
 * Le code n'est stocké qu'en BCrypt. Chaque connexion et chaque changement de compte va au journal (ADR 0021).
 * L'horloge est injectée (CLAUDE.md règle 3).
 */
@Service
public class AccountService {

    public enum Outcome { OK, BAD_CREDENTIALS, BLOCKED }

    public record LoginResult(Outcome outcome, Account account, Instant blockedUntil) {}

    private record Attempts(int failures, Instant blockedUntil) {}

    private static final Pattern NAME = Pattern.compile("^\\p{L}[\\p{L} '\\-]{1,29}$");
    private static final Pattern PIN = Pattern.compile("^\\d{4,8}$");
    private static final int MAX_TRACKED = 1000;

    private final JdbcTemplate jdbc;
    private final EventJournal journal;
    private final AccessProperties props;
    private final Clock clock;
    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private final String dummyHash = encoder.encode("0000-comparaison-factice");
    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();

    public AccountService(JdbcTemplate jdbc, EventJournal journal, AccessProperties props, Clock clock) {
        this.jdbc = jdbc;
        this.journal = journal;
        this.props = props;
        this.clock = clock;
    }

    static String idOf(String name) {
        return Normalizer.normalize(name == null ? "" : name.trim(), Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
    }

    public LoginResult login(String name, String pin) {
        String id = idOf(name);
        Instant now = clock.instant();
        Attempts a = attempts.get(id);
        if (a != null && a.blockedUntil() != null && a.blockedUntil().isAfter(now)) {
            logFailure(name, "bloqué");
            return new LoginResult(Outcome.BLOCKED, null, a.blockedUntil());
        }
        Optional<String> hash = jdbc.query("SELECT pin_hash FROM accounts WHERE id = ? AND active",
                (rs, i) -> rs.getString(1), id).stream().findFirst();
        // Même coût de calcul si le compte n'existe pas : on ne révèle pas quels prénoms existent.
        boolean ok = encoder.matches(pin == null ? "" : pin, hash.orElse(dummyHash)) && hash.isPresent();
        if (ok) {
            attempts.remove(id);
            Account account = find(id).orElseThrow();
            journal.append(EventTypes.LOGIN_SUCCEEDED, 1, Map.of("account", account.id(), "role", account.role().id()));
            return new LoginResult(Outcome.OK, account, null);
        }
        if (attempts.size() > MAX_TRACKED) {
            attempts.clear();
        }
        int failures = (a == null ? 0 : a.failures()) + 1;
        if (failures >= props.maxFailedAttempts()) {
            Instant until = now.plusSeconds(props.lockoutMinutes() * 60L);
            attempts.put(id, new Attempts(0, until));
            logFailure(name, "code faux, compte bloqué");
            return new LoginResult(Outcome.BLOCKED, null, until);
        }
        attempts.put(id, new Attempts(failures, null));
        logFailure(name, "code faux");
        return new LoginResult(Outcome.BAD_CREDENTIALS, null, null);
    }

    private void logFailure(String name, String reason) {
        String shown = name == null ? "" : name.trim();
        journal.append(EventTypes.LOGIN_FAILED, 1,
                Map.of("name", shown.length() > 40 ? shown.substring(0, 40) : shown, "reason", reason));
    }

    public Optional<Account> find(String id) {
        return jdbc.query("SELECT id, name, role, active FROM accounts WHERE id = ?", (rs, i) -> map(rs), id)
                .stream().findFirst();
    }

    public List<Account> all() {
        return jdbc.query("SELECT id, name, role, active FROM accounts ORDER BY created_at, id", (rs, i) -> map(rs));
    }

    private static Account map(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Account(rs.getString("id"), rs.getString("name"),
                Role.fromId(rs.getString("role")).orElseThrow(), rs.getBoolean("active"));
    }

    /** Crée un compte. {@code actor} est l'administrateur qui agit, ou {@code "système"} pour les comptes de démonstration. */
    public Account create(String actor, String name, Role role, String pin) {
        String clean = name == null ? "" : name.trim();
        if (!NAME.matcher(clean).matches()) {
            throw new InvalidAccountException("Prénom invalide : 2 à 30 lettres.");
        }
        checkPin(pin);
        String id = idOf(clean);
        if (find(id).isPresent()) {
            throw new InvalidAccountException("Ce prénom existe déjà.");
        }
        jdbc.update("INSERT INTO accounts(id, name, role, pin_hash, active, created_at) VALUES (?, ?, ?, ?, TRUE, ?)",
                id, clean, role.id(), encoder.encode(pin), Timestamp.from(clock.instant()));
        logChange(actor, id, "créé", "—", role.id());
        return find(id).orElseThrow();
    }

    @Transactional
    public Account setRole(String actorId, String id, Role role) {
        Account target = require(id);
        refuseSelf(actorId, id, "Tu ne peux pas changer ton propre rôle.");
        if (target.role() == role) {
            return target;
        }
        jdbc.update("UPDATE accounts SET role = ? WHERE id = ?", role.id(), id);
        requireAnAdminLeft();
        logChange(actorId, id, "rôle", target.role().id(), role.id());
        return find(id).orElseThrow();
    }

    @Transactional
    public Account setActive(String actorId, String id, boolean active) {
        Account target = require(id);
        refuseSelf(actorId, id, "Tu ne peux pas désactiver ton propre compte.");
        if (target.active() == active) {
            return target;
        }
        jdbc.update("UPDATE accounts SET active = ? WHERE id = ?", active, id);
        requireAnAdminLeft();
        logChange(actorId, id, "actif", String.valueOf(target.active()), String.valueOf(active));
        return find(id).orElseThrow();
    }

    /** Nouveau code personnel. Le code n'est jamais écrit dans le journal. */
    public void setPin(String actorId, String id, String pin) {
        require(id);
        checkPin(pin);
        jdbc.update("UPDATE accounts SET pin_hash = ? WHERE id = ?", encoder.encode(pin), id);
        attempts.remove(id);
        logChange(actorId, id, "code", "—", "nouveau code");
    }

    public boolean isEmpty() {
        return jdbc.queryForObject("SELECT count(*) FROM accounts", Integer.class) == 0;
    }

    private Account require(String id) {
        return find(id).orElseThrow(() -> new InvalidAccountException("Compte inconnu."));
    }

    private static void refuseSelf(String actorId, String id, String message) {
        if (actorId.equals(id)) {
            throw new InvalidAccountException(message);
        }
    }

    /** Garde-fou : il reste toujours au moins un administrateur actif. */
    private void requireAnAdminLeft() {
        Integer admins = jdbc.queryForObject("SELECT count(*) FROM accounts WHERE role = 'admin' AND active",
                Integer.class);
        if (admins == null || admins < 1) {
            throw new InvalidAccountException("Il doit rester au moins un administrateur actif.");
        }
    }

    private static void checkPin(String pin) {
        if (pin == null || !PIN.matcher(pin).matches()) {
            throw new InvalidAccountException("Le code personnel compte 4 à 8 chiffres.");
        }
    }

    private void logChange(String actor, String target, String what, String from, String to) {
        journal.append(EventTypes.ACCOUNT_CHANGED, 1,
                Map.of("actor", actor, "account", target, "change", what, "from", from, "to", to));
    }
}
