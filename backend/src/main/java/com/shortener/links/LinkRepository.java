package com.shortener.links;

import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class LinkRepository {
    record Link(long id, String code, String destination) {}

    private final JdbcClient database;

    LinkRepository(JdbcClient database) {
        this.database = database;
    }

    Optional<Link> find(String code) {
        return database.sql("select id, code, destination from links where code = :code")
                .param("code", code).query(Link.class).optional();
    }

    Link insert(String code, String destination) {
        var keys = new GeneratedKeyHolder();
        database.sql("insert into links (code, destination) values (:code, :destination)")
                .param("code", code).param("destination", destination)
                .update(keys);
        return new Link(Objects.requireNonNull(keys.getKey()).longValue(), code, destination);
    }
}
