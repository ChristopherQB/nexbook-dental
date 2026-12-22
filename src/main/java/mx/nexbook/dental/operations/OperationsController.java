package mx.nexbook.dental.operations;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.UUID;
import mx.nexbook.dental.identity.ClinicUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
class OperationsController {
    record Named(@NotBlank @Size(max = 120) String name) {}
    record Change(@Min(-1000000) @Max(1000000) int delta, @NotBlank @Size(max = 200) String reason) {}
    record Request(@NotBlank @Size(max = 120) String supplier, @NotBlank @Size(max = 200) String description) {}
    record Stage(@NotNull @Pattern(regexp="RECEIVED|DELIVERED") String stage) {}
    record Created(UUID id) {}
    private final OperationsService ops;
    OperationsController(OperationsService ops) {
        this.ops = ops;
    }

    @GetMapping("/materials")
    List<OperationsService.Material> materials(@AuthenticationPrincipal ClinicUser u) {
        return ops.materials(u.clinicId());
    }
    @PostMapping("/materials")
    @ResponseStatus(HttpStatus.CREATED)
    Created register(@AuthenticationPrincipal ClinicUser u, @Valid @RequestBody Named n) {
        return new Created(ops.register(u.clinicId(), n.name()));
    }
    @PutMapping("/materials/{id}/movements/{reference}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void move(@AuthenticationPrincipal ClinicUser u, @PathVariable UUID id, @PathVariable UUID reference, @Valid @RequestBody Change c) {
        ops.move(u, id, reference, c.delta(), c.reason());
    }
    @GetMapping("/materials/{id}/movements")
    List<OperationsService.Movement> history(@AuthenticationPrincipal ClinicUser u, @PathVariable UUID id) {
        return ops.history(u.clinicId(), id);
    }
    @GetMapping("/lab-orders")
    List<OperationsService.Order> orders(@AuthenticationPrincipal ClinicUser u) {
        return ops.orders(u.clinicId());
    }
    @PostMapping("/lab-orders")
    @ResponseStatus(HttpStatus.CREATED)
    Created order(@AuthenticationPrincipal ClinicUser u, @Valid @RequestBody Request r) {
        return new Created(ops.order(u.clinicId(), r.supplier(), r.description()));
    }
    @PutMapping("/lab-orders/{id}/stage")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void advance(@AuthenticationPrincipal ClinicUser u, @PathVariable UUID id, @Valid @RequestBody Stage s) {
        ops.advance(u.clinicId(), id, s.stage());
    }
    @GetMapping("/reports/financial")
    OperationsService.Totals totals(@AuthenticationPrincipal ClinicUser u) {
        return ops.totals(u.clinicId());
    }
}
