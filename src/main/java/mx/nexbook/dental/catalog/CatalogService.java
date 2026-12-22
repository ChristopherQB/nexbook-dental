package mx.nexbook.dental.catalog;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class CatalogService {
    record Item(UUID id, String name, BigDecimal priceMxn, boolean active, long version) {}
    private final JdbcClient db;

    CatalogService(JdbcClient db) { this.db = db; }

    List<Item> list(UUID clinic, boolean includeInactive) {
        return db.sql("""
                select id, name, price_mxn, active, version from dental_service
                where clinic_id = ? and (active or ?) order by active desc, lower(name), id
                """).params(clinic, includeInactive).query(Item.class).list();
    }

    @Transactional
    public Item create(UUID clinic, String name, BigDecimal price) {
        return db.sql("""
                insert into dental_service (id, clinic_id, name, price_mxn) values (?, ?, ?, ?)
                returning id, name, price_mxn, active, version
                """).params(UUID.randomUUID(), clinic, name.strip(), price).query(Item.class).single();
    }

    @Transactional
    public Item edit(UUID clinic, UUID id, String name, BigDecimal price, boolean active, long version) {
        var updated = db.sql("""
                update dental_service set name = ?, price_mxn = ?, active = ?, version = version + 1
                where id = ? and clinic_id = ? and version = ?
                returning id, name, price_mxn, active, version
                """).params(name.strip(), price, active, id, clinic, version).query(Item.class).optional();
        if (updated.isPresent()) {
            return updated.get();
        }
        boolean serviceExists = db.sql("select exists(select 1 from dental_service where id = ? and clinic_id = ?)")
                .params(id, clinic).query(Boolean.class).single();
        throw new ResponseStatusException(serviceExists ? HttpStatus.CONFLICT : HttpStatus.NOT_FOUND);
    }
}
