package db.migration.h2;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * گام ۹: وضعیت اقدام دستگاه مشمول فراخوان از چهار مقدار قدیمی
 * (PENDING/REVIEWED/FIXED/RETIRED) به گردش روشن فراخوان نگاشت می‌شود:
 * شناسایی‌شده، خارج از سرویس، اصلاح‌شده، برگشت به سرویس. قید CHECK
 * قدیمی در V1 بدون نام ساخته شده و H2 نام خودکار نامشخصی به آن
 * می‌دهد، پس نامش از information_schema خوانده و قید تازه با نام
 * روشن گذاشته می‌شود. بقیه گام ۹ در V19 است؛ در PostgreSQL همه در
 * V15 با بلوک DO انجام شده است.
 */
public class V18__recall_action_status extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();
        List<String> oldConstraints = new ArrayList<>();
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(
                     "SELECT tc.constraint_name FROM information_schema.table_constraints tc "
                             + "JOIN information_schema.check_constraints cc "
                             + "ON tc.constraint_name = cc.constraint_name "
                             + "WHERE LOWER(tc.table_name) = 'recall_equipment' "
                             + "AND cc.check_clause LIKE '%PENDING%'")) {
            while (rs.next()) {
                oldConstraints.add(rs.getString(1));
            }
        }
        try (Statement statement = connection.createStatement()) {
            for (String constraint : oldConstraints) {
                statement.execute("ALTER TABLE recall_equipment DROP CONSTRAINT \""
                        + constraint.replace("\"", "\"\"") + "\"");
            }
            statement.execute("UPDATE recall_equipment SET action_status = "
                    + "CASE action_status "
                    + "WHEN 'PENDING' THEN 'IDENTIFIED' "
                    + "WHEN 'REVIEWED' THEN 'IDENTIFIED' "
                    + "WHEN 'FIXED' THEN 'CORRECTED' "
                    + "WHEN 'RETIRED' THEN 'OUT_OF_SERVICE' "
                    + "ELSE action_status END");
            statement.execute("ALTER TABLE recall_equipment ALTER COLUMN "
                    + "action_status VARCHAR(30)");
            statement.execute("ALTER TABLE recall_equipment "
                    + "ADD CONSTRAINT recall_equipment_action_status_check "
                    + "CHECK (action_status IN ('IDENTIFIED', 'OUT_OF_SERVICE', "
                    + "'CORRECTED', 'RETURNED_TO_SERVICE'))");
        }
    }
}
