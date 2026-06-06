package org.acme.service;

import io.quarkus.hibernate.reactive.panache.Panache;
import io.quarkus.hibernate.reactive.panache.common.WithSession;
import io.quarkus.hibernate.reactive.panache.common.WithTransaction;
import io.quarkus.logging.Log;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.persistence.NoResultException;
import org.acme.entity.Author;
import org.eclipse.microprofile.graphql.*;

import java.util.List;

@GraphQLApi
public class GraphQLAuthorService {

    @Inject
    Author.Repo repo;

    @Query
    @Description("Get all Authors including all fields")
    public Uni<List<Author>> authors() {
        return Panache.withSession(repo::listAll);
    }

    @Query("getAuthor")
    @Description("Get an Author by name")
    @WithSession
    public Uni<Author> authorByName(@Name("authorName") String name) {
        return repo.findByName(name)
                .onFailure(NoResultException.class)
                .recoverWithUni(() -> {
                    Log.infof("Author: %s does not exist", name);
                    return Uni.createFrom().nullItem();
                });
    }

    @Mutation
    @WithTransaction
    @Description("Add a new Author, if it does not exist")
    public Uni<Author> add(Author author) {
        return repo.findByName(author.name).onItem().ifNotNull()
                .transformToUni(a -> {
                    Log.infof("Author: %s already exists. No persist occurs", author.name);
                    return Uni.createFrom().item(a);
                })
                .onFailure(NoResultException.class)
                .recoverWithUni(() -> {
                    Log.infof("Author: %s does not exist. Persist occurs", author.name);
                    return repo.persist(author).replaceWith(author);
                });
    }

}
