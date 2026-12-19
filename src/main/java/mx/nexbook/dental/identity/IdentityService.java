package mx.nexbook.dental.identity;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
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
    private final JdbcClient db;

    IdentityService(ClinicRepository clinics, AccountRepository accounts, PasswordEncoder encoder, JdbcClient db) {
        this.clinics = clinics;
        this.accounts = accounts;
        this.encoder = encoder;
        this.db = db;
    }

    @Override
    public ClinicUser loadUserByUsername(String email) {
        ClinicUser principal = accounts.findByEmail(normalize(email))
                .orElseThrow(() -> new UsernameNotFoundException("Credenciales inválidas"))
                .principal();
        if (!isActive(principal)) throw new UsernameNotFoundException("Credenciales inválidas");
        return principal;
    }

    boolean isActive(ClinicUser user) {
        return user.dentistId() == null || db.sql("select exists(select 1 from dentist where id = ? and clinic_id = ? and active)")
                .param(user.dentistId()).param(user.clinicId()).query(Boolean.class).single();
    }

    @Transactional
    public void register(String name, Credentials credentials) {
        Clinic clinic = clinics.save(new Clinic(name));
        createAccount(clinic.id(), null, credentials, "ADMIN");
    }

    @Transactional
    public void addReceptionist(UUID clinicId, Credentials credentials) {
        createAccount(clinicId, null, credentials, "RECEPTION");
    }

    @Transactional
    public void addDentist(UUID clinicId, UUID dentistId, Credentials credentials) {
        db.sql("select id from dentist where id = ? and clinic_id = ? and active for share")
                .param(dentistId).param(clinicId).query(UUID.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        createAccount(clinicId, dentistId, credentials, "DENTIST");
    }

    private void createAccount(UUID clinicId, UUID dentistId, Credentials credentials, String role) {
        Account account = new Account(clinicId, dentistId, normalize(credentials.email()),
                encoder.encode(credentials.password()), role);
        try {
            accounts.saveAndFlush(account);
        } catch (DataIntegrityViolationException ex) {
            if (ex.getMostSpecificCause() instanceof java.sql.SQLException sql
                    && "23505".equals(sql.getSQLState())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Correo o ficha profesional ya vinculados");
            }
            throw ex;
        }
    }

    Clinic clinic(UUID clinicId) { return clinics.findById(clinicId).orElseThrow(); }

    List<Member> members(UUID clinicId) {
        return accounts.findByClinicIdOrderByEmail(clinicId).stream()
                .map(a -> new Member(a.email(), a.role(), a.dentistId())).toList();
    }

    record Member(String email, String role, UUID dentistId) {}

    private static String normalize(String email) { return email.strip().toLowerCase(Locale.ROOT); }
}
