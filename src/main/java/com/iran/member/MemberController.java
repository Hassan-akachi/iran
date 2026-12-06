package com.iran.member;

import com.iran.member.MemberDtos.ChangeRoleRequest;
import com.iran.member.MemberDtos.ClaimPersonRequest;
import com.iran.member.MemberDtos.MemberResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/families/{familyId}/members")
public class MemberController {

    private final MemberService service;

    public MemberController(MemberService service) {
        this.service = service;
    }

    @GetMapping
    public List<MemberResponse> list(@PathVariable UUID familyId) {
        return service.list(familyId);
    }

    /** PATCH = change part of a resource (here: only the role). */
    @PatchMapping("/{memberId}")
    public MemberResponse changeRole(@PathVariable UUID familyId, @PathVariable UUID memberId,
                                     @Valid @RequestBody ChangeRoleRequest request) {
        return service.changeRole(familyId, memberId, request.role());
    }

    @DeleteMapping("/{memberId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable UUID familyId, @PathVariable UUID memberId) {
        service.remove(familyId, memberId);
    }

    @PutMapping("/me/person")
    public MemberResponse claimPerson(@PathVariable UUID familyId, @Valid @RequestBody ClaimPersonRequest request) {
        return service.claimPerson(familyId, request.personId());
    }
}
