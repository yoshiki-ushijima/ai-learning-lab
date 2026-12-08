/**
 * 概要: JDBCの取得件数・更新件数の契約を共通化する。
 * How: JdbcTemplateへ実行を委譲し、NULL・0件・複数件・SQL例外を区別する。
 */
package com.example.ailearninglab.shared.infrastructure.persistence;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;

/** SQL実行を共通化する。SQLと行変換はRepository、トランザクションはサービスが定義する。 */
@Component
public class DataAccess {
  private final JdbcTemplate jdbc;

  /**
   * 概要: 共通DB実行に使うJdbcTemplateを受け取る。
   * How: Springが管理するJdbcTemplateを保持して同じ接続・トランザクションへ参加する。
   */
  public DataAccess(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  /**
   * 概要: SQLの結果を型付き一覧として取得する。
   * How: JdbcTemplateへSQL・バインド値・RowMapperを渡し、0件は空リストで返す。
   * 補足: 一覧取得。0件は空リストを返す。
   */
  public <T> List<T> selectList(String sql, RowMapper<T> mapper, Object... parameters) {
    return jdbc.query(sql, mapper, parameters);
  }

  /**
   * 概要: SQLの単一行を取得する。
   * How: 0件はOptional.empty、1件は値、複数件は例外として区別する。
   * 補足: 単一行取得。0件はempty、複数件は例外。mapperは非nullの行オブジェクトを返す。
   */
  public <T> Optional<T> selectOne(String sql, RowMapper<T> mapper, Object... parameters) {
    List<T> rows = selectList(sql, mapper, parameters);
    if (rows.isEmpty()) {
      return Optional.empty();
    }
    // Why not: 複数行を先頭一件へ丸めると件数契約の違反を隠すため、明示的な件数例外で呼び出し元へ伝える。
    if (rows.size() != 1) {
      throw new IncorrectResultSizeDataAccessException(1, rows.size());
    }
    return Optional.of(Objects.requireNonNull(rows.get(0), "RowMapper must return a non-null row"));
  }

  /**
   * 概要: SQLの結果を列名付き一覧で取得する。
   * How: JdbcTemplateのMap取得を使い、列名・別名とNULLを保持する。
   * 補足: 列名をキーとする一覧取得。SQL NULLはMap内でもnullを保持する。
   */
  public List<Map<String, Object>> selectMaps(String sql, Object... parameters) {
    return jdbc.queryForList(sql, parameters);
  }

  /**
   * 概要: SQLの単一値を取得する。
   * How: JdbcTemplateで指定型の1行1列を取得し、SQL NULLを保持する。
   * 補足: 1行1列の値を取得する。SQL NULLはnull、0件・複数件はSpringの件数例外を返す。
   */
  public <T> T selectValue(String sql, Class<T> type, Object... parameters) {
    return jdbc.queryForObject(sql, type, parameters);
  }

  /**
   * 概要: SQLの更新を実行する。
   * How: JdbcTemplateへSQLと値をバインドし、影響行数をそのまま返す。
   * 補足: 登録・更新・削除の影響行数を返す。0件もそのまま返し、業務上の判断は呼び出し元に委ねる。
   */
  public int executeUpdate(String sql, Object... parameters) {
    return jdbc.update(sql, parameters);
  }
}
