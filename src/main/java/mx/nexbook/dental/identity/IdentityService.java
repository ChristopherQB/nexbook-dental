package mx.nexbook.dental.identity;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class IdentityService implements UserDetailsService {
    private final ClinicRepository clinics;
    private final AccountRepository accounts;
    private final PasswordEncoder encoder;

    IdentityService(ClinicRepository clinics, AccountRepository accounts, PasswordEncoder encoder) {
        this.clinics = clinics;
        this.accounts = accounts;
        this.encoder = encoder;
    }

    @Override
    public ClinicUser loadUserByUsername(String email) {
        return accounts.findByEmail(normalize(email))
                .orElseThrow(() -> new UsernameNotFoundException("Credenciales inválidas"))
                .principal();
    }

    @Transactional
    public void register(String name, Credentials credentials) {
        Clinic clinic = clinics.save(new Clinic(name));
        createAccount(clinic.id(), credentials, "ADMIN");
    }

    @Transactional
    public void addReceptionist(UUID clinicId, Credentials credentials) {
        createAccount(clinicId, credentials, "RECEPTION");
    }

    private void createAccount(UUID clinicId, Credentials credentials, String role) {
        Account account = new Account(clinicId, normalize(credentials.email()),
                encoder.encode(credentials.password()), role);
        try {
            accounts.saveAndFlush(account);
        } catch (DataIntegrityViolationException ex) {
            if (ex.getMostSpecificCause() instanceof java.sql.SQLException sql
                    && "23505".equals(sql.getSQLState())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Correo no disponible");
            }
            throw ex;
        }
    }

    String clinicName(UUID clinicId) { return clinics.findById(clinicId).orElseThrow().name(); }

    List<Member> members(UUID clinicId) {
        return accounts.findByClinicIdOrderByEmail(clinicId).stream()
                .map(a -> new Member(a.email(), a.role())).toList();
    }

    record Member(String email, String role) {}

    private static String normalize(String email) { return email.strip().toLowerCase(Locale.ROOT); }
}
