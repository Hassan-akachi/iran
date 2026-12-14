package com.iran.gedcom;

import com.iran.common.DomainRuleException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** GEDCOM, the family-tree exchange format: move a tree between Ìran and Ancestry, MyHeritage, Gramps... */
@RestController
@RequestMapping("/api/v1/families/{familyId}/gedcom")
public class GedcomController {

    private final GedcomService gedcom;

    public GedcomController(GedcomService gedcom) {
        this.gedcom = gedcom;
    }

    /** Download the tree as a .ged file. Editor or above. */
    @GetMapping(produces = "text/plain;charset=UTF-8")
    public ResponseEntity<byte[]> export(@PathVariable UUID familyId) {
        GedcomService.Export file = gedcom.export(familyId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.fileName(), StandardCharsets.UTF_8).build().toString())
                .contentType(new MediaType("text", "plain", StandardCharsets.UTF_8))
                .body(file.text().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Import a .ged file sent as the raw request body (text/plain).
     * dryRun=true (the default) only previews; send dryRun=false to save.
     */
    @PostMapping(value = "/import", consumes = {MediaType.TEXT_PLAIN_VALUE, MediaType.APPLICATION_OCTET_STREAM_VALUE, "*/*"})
    public GedcomService.ImportResult importFile(@PathVariable UUID familyId,
                                                 @RequestParam(defaultValue = "true") boolean dryRun,
                                                 HttpServletRequest request) throws IOException {
        // Read at most MAX_BYTES + 1 straight from the stream: a huge upload is refused without
        // ever being held in memory (this server has 512 MB).
        byte[] body = request.getInputStream().readNBytes(MAX_BYTES + 1);
        if (body.length > MAX_BYTES) throw new DomainRuleException("The file is too large (5 MB at most)");
        return gedcom.importFile(familyId, new String(body, StandardCharsets.UTF_8), dryRun);
    }

    static final int MAX_BYTES = 5 * 1024 * 1024;
}
