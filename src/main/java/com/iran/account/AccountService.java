package com.iran.account;

import com.iran.auth.CurrentUser;
import com.iran.auth.User;
import com.iran.auth.UserRepository;
import com.iran.common.DomainRuleException;
import com.iran.common.UnauthorizedException;
import com.iran.family.FamilyRepository;
import com.iran.jobs.MediaDeleteJob;
import com.iran.jobs.Outbox;
import com.iran.media.CloudinaryService;
import com.iran.member.FamilyMember;
import com.iran.member.FamilyMemberRepository;
import com.iran.member.Role;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * Deletes the signed-in user's account. In one transaction:
 *   1. check the password again (a stolen, unlocked phone shouldn't be enough)
 *   2. families they own: hand over to the next member, or delete the family if they were alone
 *   3. erase health records on the profile(s) they claimed (sensitive data about them)
 *   4. delete the user row: tokens, devices, notifications, RSVPs, memberships, invites, and the
 *      memories, events and health records they created go with it (ON DELETE CASCADE)
 * Their profile on each family tree stays, unclaimed: relatives built that tree together.
 * Files in Cloudinary are removed afterwards by background jobs queued in the same transaction.
 */
@Service
public class AccountService {

    public record Result(int familiesDeleted, int familiesHandedOver, List<CloudinaryService.MediaRef> files) {}

    private final UserRepository users;
    private final FamilyMemberRepository members;
    private final FamilyRepository families;
    private final PasswordEncoder passwords;
    private final JdbcTemplate jdbc;
    private final Outbox outbox;

    public AccountService(UserRepository users, FamilyMemberRepository members, FamilyRepository families,
                          PasswordEncoder passwords, JdbcTemplate jdbc, Outbox outbox) {
        this.outbox = outbox;
        this.users = users;
        this.members = members;
        this.families = families;
        this.passwords = passwords;
        this.jdbc = jdbc;
    }

    @Transactional
    public Result deleteMe(String password, String confirm) {
        if (!AccountRules.CONFIRM_WORD.equals(confirm == null ? null : confirm.trim())) {
            throw new DomainRuleException("Type " + AccountRules.CONFIRM_WORD + " to confirm");
        }
        User me = users.findById(CurrentUser.id()).orElseThrow(() -> new UnauthorizedException("Account no longer exists"));
        if (password == null || !passwords.matches(password, me.getPasswordHash())) {
            // 422, not 401: a 401 would make the app refresh its token and retry for nothing.
            throw new DomainRuleException("Password is incorrect");
        }
        UUID uid = me.getId();
        List<CloudinaryService.MediaRef> files = new ArrayList<>();
        int deleted = 0, handedOver = 0;

        List<FamilyMember> mine = members.findByUserId(uid);
        List<UUID> claimed = mine.stream().map(FamilyMember::getPersonId).filter(Objects::nonNull).toList();

        for (FamilyMember m : mine) {
            if (m.getRole() != Role.OWNER) continue;
            List<FamilyMember> others = members.findByFamilyId(m.getFamilyId()).stream()
                    .filter(o -> !o.getUserId().equals(uid)).toList();
            Optional<FamilyMember> next = AccountRules.successor(others);
            if (next.isPresent()) {
                next.get().setRole(Role.OWNER);
                handedOver++;
            } else {
                files.addAll(familyFiles(m.getFamilyId()));
                families.deleteById(m.getFamilyId()); // everything in it cascades
                deleted++;
            }
        }
        members.flush();

        // Media in memories they created (those memories are deleted with the account).
        files.addAll(jdbc.query("""
                SELECT mm.public_id, mm.kind, mm.delivery FROM memory_media mm JOIN memories m ON m.id = mm.memory_id
                WHERE m.created_by = ?""", (rs, i) -> media(rs.getString(1), rs.getString(2), rs.getString(3)), uid));

        // Health information about them, whoever wrote it.
        for (UUID personId : claimed) {
            jdbc.update("DELETE FROM health_records WHERE person_id = ?", personId);
        }

        // Files go in the background, queued in this transaction: if anything above fails and
        // rolls back, no file is deleted; if it commits, every file will be (with retries).
        MediaDeleteJob.enqueue(outbox, files);

        users.delete(me);
        users.flush();
        jdbc.update("INSERT INTO account_deletions (families_deleted, families_handed_over, media_files) VALUES (?, ?, ?)",
                deleted, handedOver, files.size());
        return new Result(deleted, handedOver, files);
    }

    private List<CloudinaryService.MediaRef> familyFiles(UUID familyId) {
        List<CloudinaryService.MediaRef> out = new ArrayList<>(jdbc.query("""
                SELECT mm.public_id, mm.kind, mm.delivery FROM memory_media mm JOIN memories m ON m.id = mm.memory_id
                WHERE m.family_id = ?""", (rs, i) -> media(rs.getString(1), rs.getString(2), rs.getString(3)), familyId));
        out.addAll(jdbc.query("SELECT profile_photo_public_id FROM persons WHERE family_id = ? AND profile_photo_public_id IS NOT NULL",
                (rs, i) -> new CloudinaryService.MediaRef(rs.getString(1), "image"), familyId));
        out.addAll(jdbc.query("SELECT logo_public_id FROM families WHERE id = ? AND logo_public_id IS NOT NULL",
                (rs, i) -> new CloudinaryService.MediaRef(rs.getString(1), "image"), familyId));
        return out;
    }

    private static CloudinaryService.MediaRef media(String publicId, String kind, String delivery) {
        return new CloudinaryService.MediaRef(publicId, "PHOTO".equals(kind) ? "image" : "video", delivery);
    }
}
