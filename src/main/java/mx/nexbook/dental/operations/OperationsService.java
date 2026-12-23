package mx.nexbook.dental.operations;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import mx.nexbook.dental.identity.ClinicUser;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class OperationsService {
    private static final int MAX_STOCK = 1_000_000;

    record Material(UUID id,String name,int stock) {}
    record Order(UUID id,String supplier,String description,String stage) {}
    record Movement(UUID reference,int delta,String reason,String actor,OffsetDateTime recordedAt) {}
    record Totals(long budgets,BigDecimal total,BigDecimal paid,BigDecimal balance) {}
    private final JdbcClient db;
    OperationsService(JdbcClient db) { this.db=db; }

    List<Material> materials(UUID clinic) {
        return db.sql("select id,name,stock from material where clinic_id=? order by name,id").param(clinic).query(Material.class).list();
    }

    UUID register(UUID clinic,String name) {
        UUID id=UUID.randomUUID();
        db.sql("insert into material(id,clinic_id,name) values (?,?,?)").params(id,clinic,name.strip()).update();
        return id;
    }

    @Transactional
    public void move(ClinicUser user,UUID material,UUID reference,int delta,String reason) {
        int stock=db.sql("select stock from material where clinic_id=? and id=? for update")
                .params(user.clinicId(),material).query(Integer.class).optional().orElseThrow(OperationsService::missing);
        var existingMovement = db.sql("select reference,delta,reason,actor,recorded_at from stock_movement where material_id=? and reference=?")
                .params(material,reference).query(Movement.class).optional();
        if (existingMovement.isPresent()) {
            var movement = existingMovement.get();
            if (movement.delta() != delta || !movement.reason().equals(reason.strip())) {
                throw conflict();
            }
            return;
        }
        int resultingStock = stock + delta;
        if (delta == 0 || resultingStock < 0 || resultingStock > MAX_STOCK) {
            throw conflict();
        }
        db.sql("update material set stock=stock+? where id=?").params(delta,material).update();
        db.sql("insert into stock_movement(material_id,reference,delta,reason,actor) values (?,?,?,?,?)")
                .params(material,reference,delta,reason.strip(),user.getUsername()).update();
    }

    List<Movement> history(UUID clinic,UUID id) {
        db.sql("select id from material where clinic_id=? and id=?").params(clinic,id).query(UUID.class)
                .optional().orElseThrow(OperationsService::missing);
        return db.sql("select reference,delta,reason,actor,recorded_at from stock_movement where material_id=? order by recorded_at desc,reference")
                .param(id).query(Movement.class).list();
    }

    List<Order> orders(UUID clinic) {
        return db.sql("select id,supplier,description,stage from lab_order where clinic_id=? order by created_at desc,id")
                .param(clinic).query(Order.class).list();
    }

    UUID order(UUID clinic,String supplier,String description) {
        UUID id=UUID.randomUUID();
        db.sql("insert into lab_order(id,clinic_id,supplier,description) values (?,?,?,?)")
                .params(id,clinic,supplier.strip(),description.strip()).update();
        return id;
    }

    @Transactional
    public void advance(UUID clinic, UUID id, String nextStage) {
        String currentStage = db.sql("select stage from lab_order where clinic_id=? and id=? for update")
                .params(clinic, id).query(String.class).optional().orElseThrow(OperationsService::missing);
        if (currentStage.equals(nextStage)) {
            return;
        }
        boolean receivingOrder = currentStage.equals("REQUESTED") && nextStage.equals("RECEIVED");
        boolean deliveringOrder = currentStage.equals("RECEIVED") && nextStage.equals("DELIVERED");
        if (!receivingOrder && !deliveringOrder) {
            throw conflict();
        }
        db.sql("update lab_order set stage=? where id=?").params(nextStage, id).update();
    }

    Totals totals(UUID clinic) {
        return db.sql("""
                select count(*) as budgets,coalesce(sum(total),0) as total,coalesce(sum(paid),0) as paid,
                       coalesce(sum(balance),0) as balance from plan_balance where clinic_id=? and quoted
                """).param(clinic).query(Totals.class).single();
    }
    private static ResponseStatusException missing(){return new ResponseStatusException(HttpStatus.NOT_FOUND);}
    private static ResponseStatusException conflict(){return new ResponseStatusException(HttpStatus.CONFLICT);}
}
