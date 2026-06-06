package org.acme.entity;

import io.quarkus.hibernate.panache.PanacheEntity;
import io.quarkus.hibernate.panache.PanacheRepository;
import io.smallrye.mutiny.Uni;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.processing.Find;
import org.hibernate.annotations.processing.HQL;

import java.util.List;

@Entity
@Table(name = "authors")
public class Author extends PanacheEntity {

    @Column(nullable = false, unique = true)
    public String name;

    public String country;


    // Reactive managed - single repo for all blocking operations
    public interface Repo extends PanacheRepository.Reactive<Author, Long> {

        @Find
        Uni<Author> findByName(String name);

        @HQL("where country = :country order by name")
        Uni<List<Author>> findByCountry(String country);
    }

    // Reactive stateless — for read-heavy endpoints (returns Uni)
    public interface ReadRepo extends PanacheRepository.Reactive.Stateless<Author, Long> {

        @HQL("where country = :country order by name")
        Uni<Author> findByCountry(String country);

        @HQL("where name = :name order by name")
        Uni<Author> findByName(String name);
    }

}
