package com.example.Blogging_Platform_V.controller.rest;

import org.springframework.security.access.prepost.PreAuthorize;
import static com.example.Blogging_Platform_V.controller.rest.ApiResponse.ok;

import com.example.Blogging_Platform_V.dto.UserCreate;
import com.example.Blogging_Platform_V.dto.UserUpdate;
import com.example.Blogging_Platform_V.entity.User;
import com.example.Blogging_Platform_V.service.UserService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserService users;

    public UserController(UserService users) {
        this.users = users;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public ApiResponse<List<User>> list() {
        return ok("Users found.", users.list());
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'AUTHOR', 'READER')")
    @GetMapping("/{id}")
    public ApiResponse<User> get(@PathVariable Long id) {
        return ok("User found.", users.get(id));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<User> create(@Valid @RequestBody UserCreate input) {
        return ok("User created.", users.create(input.getUsername(), input.getEmail(), input.getDisplayName(),
                input.getPassword(), input.getRole()));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    public ApiResponse<User> update(@PathVariable Long id, @Valid @RequestBody UserUpdate input) {
        return ok("User updated.", users.update(id, input.getEmail(), input.getDisplayName()));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        users.delete(id);
        return ok("User deleted.", null);
    }
}
