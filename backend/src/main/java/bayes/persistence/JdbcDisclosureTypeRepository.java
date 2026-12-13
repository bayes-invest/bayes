package bayes.persistence;

import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.disclosure.DisclosureTypeRule;
import bayes.domain.disclosure.port.DisclosureTypeRepository;
import bayes.persistence.sql.DisclosureTypeSql;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
@RequiredArgsConstructor
public class JdbcDisclosureTypeRepository implements DisclosureTypeRepository {

    private final NamedParameterJdbcTemplate jdbc;

    @Override
    public List<DisclosureTypeRule> findAll() {
        return jdbc.query(DisclosureTypeSql.SELECT_ALL, (rs, rowNum) -> new DisclosureTypeRule(
                DisclosureTypeCode.valueOf(rs.getString("type_code")),
                rs.getString("name_regex"),
                rs.getBoolean("is_important"),
                rs.getBoolean("enabled")));
    }
}
