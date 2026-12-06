package com.iran.person;

import com.iran.member.FamilyAccess;
import com.iran.member.Role;
import com.iran.person.PersonDtos.PersonRequest;
import com.iran.person.PersonDtos.PersonResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * People always live inside a family, so the family id is part of every URL.
 * Reading needs VIEWER; changing the tree needs EDITOR.
 */
@RestController
@RequestMapping("/api/v1/families/{familyId}/persons")
public class PersonController {

    private final PersonService service;
    private final FamilyAccess access;

    public PersonController(PersonService service, FamilyAccess access) {
        this.service = service;
        this.access = access;
    }

    @GetMapping
    public List<PersonResponse> list(@PathVariable UUID familyId) {
        access.require(familyId, Role.VIEWER);
        return service.list(familyId).stream().map(p -> PersonResponse.from(p, null)).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PersonResponse create(@PathVariable UUID familyId, @Valid @RequestBody PersonRequest request) {
        access.require(familyId, Role.EDITOR);
        return PersonResponse.from(service.create(familyId, request), null);
    }

    @GetMapping("/{personId}")
    public PersonResponse get(@PathVariable UUID familyId, @PathVariable UUID personId) {
        access.require(familyId, Role.VIEWER);
        return PersonResponse.from(service.get(familyId, personId), null);
    }

    @PutMapping("/{personId}")
    public PersonResponse update(@PathVariable UUID familyId, @PathVariable UUID personId,
                                 @Valid @RequestBody PersonRequest request) {
        access.require(familyId, Role.EDITOR);
        return PersonResponse.from(service.update(familyId, personId, request), null);
    }

    @DeleteMapping("/{personId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID familyId, @PathVariable UUID personId) {
        access.require(familyId, Role.EDITOR);
        service.delete(familyId, personId);
    }
}
