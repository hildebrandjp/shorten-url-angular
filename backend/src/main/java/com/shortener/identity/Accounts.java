package com.shortener.identity;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
final class Accounts implements UserDetailsService {
    private final JdbcClient database;
    private final PasswordEncoder passwords;
    private final SessionSettings operator;

    Accounts(JdbcClient database, PasswordEncoder passwords, SessionSettings operator) {
        this.database = database;
        this.passwords = passwords;
        this.operator = operator;
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        if (operator.username().equalsIgnoreCase(username)) {
            return User.withUsername(operator.username()).password(operator.passwordHash()).roles("OPERATOR").build();
        }
        return database.sql("select username, password_hash from accounts where username = ?")
                .param(username)
                .query((row, index) -> User.withUsername(row.getString("username"))
                        .password(row.getString("password_hash")).roles("USER").build())
                .optional().orElseThrow(() -> new UsernameNotFoundException("Unknown account"));
    }

    boolean register(String username, String password) {
        if (operator.username().equalsIgnoreCase(username)) return false;
        try {
            database.sql("insert into accounts (username, password_hash) values (?, ?)")
                    .params(username, passwords.encode(password)).update();
            return true;
        } catch (DuplicateKeyException unavailable) {
            return false;
        }
    }
}
