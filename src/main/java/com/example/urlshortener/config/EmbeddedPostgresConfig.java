package com.example.urlshortener.config;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;

import java.io.IOException;

import javax.sql.DataSource;

/**
 * Boots a real embedded PostgreSQL instance (zonky) when the {@code embedded-pg}
 * profile is active.
 */
@Configuration
@Profile("embedded-pg")
public class EmbeddedPostgresConfig {

    /** Lifecycle-managed embedded Postgres instance. Closed via destroyMethod. */
    @Bean(destroyMethod = "close")
    @Primary
    EmbeddedPostgres embeddedPostgres() throws IOException {
        return EmbeddedPostgres.builder().start();
    }

    /** Primary DataSource backed by the embedded Postgres instance. */
    @Bean
    @Primary
    DataSource dataSource(EmbeddedPostgres embeddedPostgres) {
        return embeddedPostgres.getPostgresDatabase();
    }
}