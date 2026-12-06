package com.iran.invite;

import com.iran.family.FamilyDtos.MyFamilyResponse;
import com.iran.invite.InviteDtos.CreateInviteRequest;
import com.iran.invite.InviteDtos.InvitePreview;
import com.iran.invite.InviteDtos.InviteResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class InviteController {

    private final InviteService service;

    public InviteController(InviteService service) {
        this.service = service;
    }

    // ----- managed by family admins -----

    @PostMapping("/families/{familyId}/invites")
    @ResponseStatus(HttpStatus.CREATED)
    public InviteResponse create(@PathVariable UUID familyId, @Valid @RequestBody CreateInviteRequest request) {
        return service.create(familyId, request);
    }

    @GetMapping("/families/{familyId}/invites")
    public List<InviteResponse> list(@PathVariable UUID familyId) {
        return service.list(familyId);
    }

    @DeleteMapping("/families/{familyId}/invites/{inviteId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@PathVariable UUID familyId, @PathVariable UUID inviteId) {
        service.revoke(familyId, inviteId);
    }

    // ----- used by the person who received the code -----

    @GetMapping("/invites/{code}")
    public InvitePreview preview(@PathVariable String code) {
        return service.preview(code);
    }

    @PostMapping("/invites/{code}/accept")
    public MyFamilyResponse accept(@PathVariable String code) {
        return service.accept(code);
    }
}
