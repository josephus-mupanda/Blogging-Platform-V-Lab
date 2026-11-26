package com.example.Blogging_Platform_V.controller.rest;

import org.springframework.security.access.prepost.PreAuthorize;
import static com.example.Blogging_Platform_V.controller.rest.ApiResponse.ok;

import com.example.Blogging_Platform_V.dto.TagInput;
import com.example.Blogging_Platform_V.entity.Tag;
import com.example.Blogging_Platform_V.service.TagService;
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
@RequestMapping("/api/tags")
public class TagController {
    private final TagService tags;

    public TagController(TagService tags) {
        this.tags = tags;
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'AUTHOR', 'READER')")
    @GetMapping
    public ApiResponse<List<Tag>> list() {
        return ok("Tags found.", tags.list());
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'AUTHOR', 'READER')")
    @GetMapping("/{id}")
    public ApiResponse<Tag> get(@PathVariable Long id) {
        return ok("Tag found.", tags.get(id));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'AUTHOR')")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<Tag> create(@Valid @RequestBody TagInput input) {
        return ok("Tag created.", tags.create(input.getName()));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'AUTHOR')")
    @PutMapping("/{id}")
    public ApiResponse<Tag> update(@PathVariable Long id, @Valid @RequestBody TagInput input) {
        return ok("Tag updated.", tags.update(id, input.getName()));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        tags.delete(id);
        return ok("Tag deleted.", null);
    }
}
