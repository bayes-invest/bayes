package bayes.persistence.sql;

public final class HolidaySql {

    public static final String DELETE_BETWEEN = """
            DELETE FROM holiday
            WHERE holiday_date BETWEEN :from AND :to
            """;

    public static final String INSERT = """
            INSERT INTO holiday (holiday_date, seq, name)
            VALUES (:date, :seq, :name)
            """;

    public static final String SELECT_BETWEEN = """
            SELECT holiday_date, name
            FROM holiday
            WHERE holiday_date BETWEEN :from AND :to
            ORDER BY holiday_date, seq
            """;

    private HolidaySql() {
    }
}
