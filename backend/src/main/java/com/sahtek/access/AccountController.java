package com.sahtek.access;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Comptes et rôles : réservé à l'administrateur. */
@RestController
@RequestMapping("/api/admin/accounts")
@RequiresRole(Role.ADMIN)
public class AccountController {

    public record AccountView(String id, String name, String role, String roleLabel, boolean active) {
        static AccountView of(Account a) {
            return new AccountView(a.id(), a.name(), a.role().id(), a.role().label(), a.active());
        }
    }

    public record CreateRequest(String name, String role, String pin) {}

    /** Champs optionnels : seuls ceux qui sont fournis changent. */
    public record UpdateRequest(String role, Boolean active, String pin) {}

    private final AccountService accounts;

    public AccountController(AccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping
    public List<AccountView> list() {
        return accounts.all().stream().map(AccountView::of).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountView create(@RequestBody CreateRequest body,
                              @RequestAttribute(AccessInterceptor.REQUEST_KEY) SessionUser actor) {
        Role role = Role.fromId(body.role()).orElseThrow(() -> new InvalidAccountException("Rôle inconnu."));
        return AccountView.of(accounts.create(actor.accountId(), body.name(), role, body.pin()));
    }

    @PutMapping("/{id}")
    public AccountView update(@PathVariable String id, @RequestBody UpdateRequest body,
                              @RequestAttribute(AccessInterceptor.REQUEST_KEY) SessionUser actor) {
        if (body.role() != null) {
            Role role = Role.fromId(body.role()).orElseThrow(() -> new InvalidAccountException("Rôle inconnu."));
            accounts.setRole(actor.accountId(), id, role);
        }
        if (body.active() != null) {
            accounts.setActive(actor.accountId(), id, body.active());
        }
        if (body.pin() != null) {
            accounts.setPin(actor.accountId(), id, body.pin());
        }
        return AccountView.of(accounts.find(id).orElseThrow(() -> new InvalidAccountException("Compte inconnu.")));
    }
}
