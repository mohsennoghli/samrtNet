package db.migration.h2;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * گام ۶: وضعیت تازه «برگشت برای اصلاح» (RETURNED) به قید CHECK وضعیت
 * دستور کار اضافه می‌شود. در V1 قید وضعیت بدون نام ساخته شده و H2 نام
 * خودکار نامشخصی به آن می‌دهد، پس با SQL ساده نمی‌شود حذفش کرد؛ اینجا
 * نام قید از information_schema خوانده و قید تازه با نام روشن گذاشته
 * می‌شود. در PostgreSQL همین کار در V12 با بلوک DO انجام شده است.
 */
public class V14__work_order_returned_status extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();
        List<String> oldConstraints = new ArrayList<>();
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(
                     "SELECT tc.constraint_name FROM information_schema.table_constraints tc "
                             + "JOIN information_schema.check_constraints cc "
                             + "ON tc.constraint_name = cc.constraint_name "
                             + "WHERE LOWER(tc.table_name) = 'work_orders' "
                             + "AND cc.check_clause LIKE '%WAITING_DECISION%'")) {
            while (rs.next()) {
                oldConstraints.add(rs.getString(1));
            }
        }
        try (Statement statement = connection.createStatement()) {
            for (String constraint : oldConstraints) {
                statement.execute("ALTER TABLE work_orders DROP CONSTRAINT \""
                        + constraint.replace("\"", "\"\"") + "\"");
            }
            statement.execute("ALTER TABLE work_orders ADD CONSTRAINT work_orders_status_check "
                    + "CHECK (status IN ('NEW', 'ASSIGNED', 'IN_PROGRESS', 'WAITING_PART', "
                    + "'WAITING_DECISION', 'DONE', 'RETURNED', 'CLOSED'))");
        }
    }
}
