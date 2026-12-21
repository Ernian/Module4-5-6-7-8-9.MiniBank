package com.minibank.controller;

import com.minibank.dto.CommentDto;
import com.minibank.dto.PostDto;
import com.minibank.dto.UserDto;
import com.minibank.service.JsonPlaceHolderService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;

@RestController
@RequestMapping("/side-api")
public class ExternalApiController {
    private final JsonPlaceHolderService service;

    public ExternalApiController(
            JsonPlaceHolderService jsonPlaceHolderService
    ) {
        this.service = jsonPlaceHolderService;
    }

    @GetMapping("/sequential")
    public ResponseEntity<?> fetchDataSequential() {
        long start = System.currentTimeMillis();
        List<UserDto> users = service.fetchAllUsers();
        List<PostDto> posts = service.fetchAllPosts();
        List<CommentDto> comments = service.fetchAllComments();
        long end = System.currentTimeMillis();


        return ResponseEntity.ok().body(
                Map.of(
                        "time", end - start,
                        "users", users,
                        "posts", posts,
                        "comments", comments
                )
        );
    }

    @GetMapping("/parallel")
    public ResponseEntity<?> fetchDataParallel() {
        try (var executorService = Executors.newVirtualThreadPerTaskExecutor()) {
            long start = System.currentTimeMillis();

            var users = CompletableFuture.supplyAsync(
                    service::fetchAllUsers,
                    executorService
            );

            var posts = CompletableFuture.supplyAsync(
                    service::fetchAllPosts,
                    executorService
            );

            var comments = CompletableFuture.supplyAsync(
                    service::fetchAllComments,
                    executorService
            );

            CompletableFuture.allOf(users, posts, comments).join();

            long end = System.currentTimeMillis();

            return ResponseEntity.ok().body(
                    Map.of(
                            "time", end - start,
                            "users", users.join(),
                            "posts", posts.join(),
                            "comments", comments.join()
                    )
            );
        }
    }
}
