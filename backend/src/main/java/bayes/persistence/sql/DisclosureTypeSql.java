package bayes.persistence.sql;

public final class DisclosureTypeSql {

    public static final String SELECT_ALL = """
            SELECT type_code, name_regex, is_important, enabled
            FROM disclosure_type
            ORDER BY type_code
            """;

    private DisclosureTypeSql() {
    }
}
