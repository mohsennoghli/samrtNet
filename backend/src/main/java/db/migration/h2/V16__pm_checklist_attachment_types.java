package db.migration.h2;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * گام ۷: عکس راهنما و عکس نتیجه مرحله‌های چک‌لیست PM در جدول attachments
 * نگه داشته می‌شوند؛ مالک‌های تازه (PM_TEMPLATE_STEP / PM_EXECUTION_STEP)
 * و نوع‌های تازه (PM_GUIDE_PHOTO / PM_RESULT_PHOTO) به قیدهای CHECK آن
 * جدول اضافه می‌شوند. قیدهای V11 بدون نام ساخته شده‌اند و H2 نام خودکار
 * نامشخص می‌دهد، پس مثل V14 نامشان از information_schema خوانده می‌شود.
 * در PostgreSQL همین کار در V13 با بلوک DO انجام شده است.
 */
public class V16__pm_checklist_attachment_types extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();
        dropCheckConstraints(connection, "%EQUIPMENT_PHOTO%");
        dropCheckConstraints(connection, "%WORK_ORDER%");
        try (Statement statement = connection.createStatement()) {
            statement.execute("ALTER TABLE attachments ADD CONSTRAINT attachments_owner_type_check "
                    + "CHECK (owner_type IN ('EQUIPMENT', 'WORK_ORDER', "
                    + "'PM_TEMPLATE_STEP', 'PM_EXECUTION_STEP'))");
            statement.execute("ALTER TABLE attachments ADD CONSTRAINT attachments_doc_type_check "
                    + "CHECK (doc_type IN ('EQUIPMENT_PHOTO', 'WORK_PHOTO', 'BEFORE_PHOTO', "
                    + "'AFTER_PHOTO', 'MANUAL', 'WARRANTY', 'INVOICE', 'MINUTES', "
                    + "'CERTIFICATE', 'SERVICE_REPORT', 'CONTRACT', 'PM_GUIDE_PHOTO', "
                    + "'PM_RESULT_PHOTO', 'OTHER'))");
        }
    }

    private void dropCheckConstraints(Connection connection, String clauseLike)
            throws Exception {
        List<String> oldConstraints = new ArrayList<>();
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(
                     "SELECT tc.constraint_name FROM information_schema.table_constraints tc "
                             + "JOIN information_schema.check_constraints cc "
                             + "ON tc.constraint_name = cc.constraint_name "
                             + "WHERE LOWER(tc.table_name) = 'attachments' "
                             + "AND cc.check_clause LIKE '" + clauseLike + "'")) {
            while (rs.next()) {
                oldConstraints.add(rs.getString(1));
            }
        }
        try (Statement statement = connection.createStatement()) {
            for (String constraint : oldConstraints) {
                statement.execute("ALTER TABLE attachments DROP CONSTRAINT \""
                        + constraint.replace("\"", "\"\"") + "\"");
            }
        }
    }
}
