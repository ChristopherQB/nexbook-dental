package mx.nexbook.dental.catalog;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import mx.nexbook.dental.identity.ClinicUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/services")
class CatalogController {
    record Creation(@NotBlank @Size(max=120) String name,
                    @NotNull @PositiveOrZero @Digits(integer=10, fraction=2) BigDecimal priceMxn) {}
    record Edit(@NotBlank @Size(max=120) String name,
                @NotNull @PositiveOrZero @Digits(integer=10, fraction=2) BigDecimal priceMxn,
                @NotNull Boolean active, @NotNull @PositiveOrZero Long version) {}
    private final CatalogService catalog;

    CatalogController(CatalogService catalog) { this.catalog = catalog; }

    @GetMapping
    List<CatalogService.Item> list(@AuthenticationPrincipal ClinicUser user) {
        return catalog.list(user.clinicId(), user.isAdministrator());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    CatalogService.Item create(@AuthenticationPrincipal ClinicUser user, @Valid @RequestBody Creation input) {
        return catalog.create(user.clinicId(), input.name(), input.priceMxn());
    }

    @PutMapping("/{id}")
    CatalogService.Item edit(@AuthenticationPrincipal ClinicUser user, @PathVariable UUID id, @Valid @RequestBody Edit input) {
        return catalog.edit(user.clinicId(), id, input.name(), input.priceMxn(), input.active(), input.version());
    }
}
