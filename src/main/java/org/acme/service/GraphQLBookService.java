package org.acme.service;

import io.quarkus.hibernate.reactive.panache.common.WithSession;
import io.quarkus.hibernate.reactive.panache.common.WithTransaction;
import io.quarkus.logging.Log;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.persistence.NoResultException;
import org.acme.entity.Author;
import org.acme.entity.Book;
import org.eclipse.microprofile.graphql.Description;
import org.eclipse.microprofile.graphql.GraphQLApi;
import org.eclipse.microprofile.graphql.Mutation;
import org.eclipse.microprofile.graphql.Query;

import java.util.List;

// annotation indicates that the CDI bean will be a GraphQL endpoint
@GraphQLApi
public class GraphQLBookService {

    @Inject
    Book.Repo repo;

    @Inject
    Author.Repo authorRepo;

    // if annotations with no parameters, use method name as query name
    @Query("allBooks")
    @WithSession
    @Description("Get all books, including all fields")
    // Panache.withSession(() -> repo.listAll()) — opens session, runs lambda, closes
    public Uni<List<Book>> books() {
        return repo.findBooksWithAuthors();
    }


    @Mutation
    @WithTransaction
    @Description("Register a new book, if book does not exist")
    // Panache.withTransaction(() -> repo.persist(book).replaceWith(book)) — session + tx
    public Uni<Book> register(Book book) {
        return authorRepo.findByName(book.author.name)
                .onItem().ifNotNull()
                .transformToUni(author -> {
                    Log.info("Author found, use it!");
                    book.author = author;
                    return repo.persist(book)
                            .replaceWith(book);
                })
                .onFailure(NoResultException.class)
                .recoverWithUni(() -> {
                    Log.info("Author not found, creating new one!");
                    return repo.persist(book)
                            .replaceWith(book);
                });
    }
}
