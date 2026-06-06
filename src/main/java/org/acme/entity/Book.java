package org.acme.entity;

import io.quarkus.hibernate.panache.PanacheRepository;
import io.quarkus.hibernate.panache.WithId;
import io.smallrye.mutiny.Uni;
import jakarta.persistence.*;

import java.util.List;

@Entity
@Table(name = "books")
public class Book extends WithId.AutoLong {

    @Column(nullable = false)
    public String title;

    public int year;

    @ManyToOne(
            fetch = FetchType.LAZY,
            cascade = {CascadeType.PERSIST, CascadeType.MERGE}
    )
    @JoinColumn(name = "author_id")
    public Author author;


    public interface Repo extends PanacheRepository.Reactive<Book, Long> {

        default Uni<List<Book>> findBooksWithAuthors() {
            return find("select distinct b from Book b left join fetch b.author")
                    .list();
        }
    }
}
