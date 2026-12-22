package com.sahtek.access;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Comptes de démonstration SIMULÉS, créés au premier démarrage si la table est vide et si
 * {@code sahtek.access.demo-enabled} est vrai. Les codes viennent de la configuration (variables d'environnement) ;
 * à couper et à remplacer avant tout déploiement réel.
 */
@Component
public class DemoAccountsSeeder implements ApplicationRunner {

    private final AccountService accounts;
    private final AccessProperties props;

    public DemoAccountsSeeder(AccountService accounts, AccessProperties props) {
        this.accounts = accounts;
        this.props = props;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!props.demoEnabled() || !accounts.isEmpty()) {
            return;
        }
        for (var d : props.demoAccounts()) {
            accounts.create("système", d.name(), Role.fromId(d.role()).orElseThrow(), d.pin());
        }
    }
}
