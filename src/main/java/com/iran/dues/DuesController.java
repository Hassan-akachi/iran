package com.iran.dues;

import com.iran.dues.DuesDtos.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/families/{familyId}/dues")
public class DuesController {

    private final DuesService dues;

    public DuesController(DuesService dues) {
        this.dues = dues;
    }

    @GetMapping
    public List<DuesResponse> list(@PathVariable UUID familyId) {
        return dues.list(familyId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DuesResponse create(@PathVariable UUID familyId, @Valid @RequestBody DuesRequest req) {
        return dues.create(familyId, req);
    }

    @GetMapping("/{duesId}")
    public DuesResponse get(@PathVariable UUID familyId, @PathVariable UUID duesId) {
        return dues.get(familyId, duesId);
    }

    @PutMapping("/{duesId}")
    public DuesResponse update(@PathVariable UUID familyId, @PathVariable UUID duesId, @Valid @RequestBody DuesRequest req) {
        return dues.update(familyId, duesId, req);
    }

    public record CloseRequest(boolean closed) {}

    @PutMapping("/{duesId}/closed")
    public DuesResponse close(@PathVariable UUID familyId, @PathVariable UUID duesId, @RequestBody CloseRequest req) {
        return dues.close(familyId, duesId, req.closed());
    }

    @DeleteMapping("/{duesId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID familyId, @PathVariable UUID duesId) {
        dues.delete(familyId, duesId);
    }

    @PostMapping("/{duesId}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public DuesResponse pay(@PathVariable UUID familyId, @PathVariable UUID duesId, @Valid @RequestBody PaymentRequest req) {
        return dues.addPayment(familyId, duesId, req);
    }

    @DeleteMapping("/{duesId}/payments/{paymentId}")
    public DuesResponse deletePayment(@PathVariable UUID familyId, @PathVariable UUID duesId, @PathVariable UUID paymentId) {
        return dues.deletePayment(familyId, duesId, paymentId);
    }
}
