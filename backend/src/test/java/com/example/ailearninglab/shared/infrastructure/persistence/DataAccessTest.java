/**
 * 概要: 共通DB部品の取得・更新・例外契約を確認する。
 * What: 件数、NULL、順序、バインド、影響行数、SQL例外の伝播を検証する。
 */
package com.example.ailearninglab.shared.infrastructure.persistence;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.jdbc.BadSqlGrammarException;
import org.springframework.transaction.annotation.Transactional;

@EnabledIfSystemProperty(named = "run.db.tests", matches = "true")
@SpringBootTest(
    properties = {
      "spring.datasource.url=${SPRING_DATASOURCE_URL:jdbc:postgresql://127.0.0.1:1/disabled}",
      "spring.datasource.username=${SPRING_DATASOURCE_USERNAME:disabled}",
      "spring.datasource.password=${SPRING_DATASOURCE_PASSWORD:}"
    })
@Transactional
class DataAccessTest {
  @Autowired DataAccess dataAccess;

  /**
   * 概要: 一覧取得の契約を確認する。
   * What: SQL順序を保持し、0件は空リストを返す。
   */
  @Test
  void listsRetainOrderAndReturnEmptyForNoRows() {
    assertEquals(
        List.of(2, 1),
        dataAccess.selectList(
            "select n from (values (1),(2)) as v(n) order by n desc", (rs, row) -> rs.getInt("n")));
    assertTrue(dataAccess.selectList("select 1 where false", (rs, row) -> rs.getInt(1)).isEmpty());
  }

  /**
   * 概要: 単一行取得の件数を確認する。
   * What: 0件・1件・複数件をそれぞれOptional空・値・例外で区別する。
   */
  @Test
  void singleRowDistinguishesAbsentSingleAndMultipleRows() {
    assertTrue(dataAccess.selectOne("select 1 where false", (rs, row) -> rs.getInt(1)).isEmpty());
    assertEquals(
        7, dataAccess.selectOne("select ?::integer", (rs, row) -> rs.getInt(1), 7).orElseThrow());
    var error =
        assertThrows(
            IncorrectResultSizeDataAccessException.class,
            () ->
                dataAccess.selectOne(
                    "select n from (values (1),(2)) as v(n)", (rs, row) -> rs.getInt(1)));
    assertEquals(1, error.getExpectedSize());
    assertEquals(2, error.getActualSize());
  }

  /**
   * 概要: RowMapperのnull結果を確認する。
   * What: 行オブジェクトのnullを未取得へ置き換えず拒否する。
   */
  @Test
  void nullRowMappingIsRejectedRatherThanTreatedAsAbsent() {
    assertThrows(
        NullPointerException.class, () -> dataAccess.selectOne("select 1", (rs, row) -> null));
  }

  /**
   * 概要: Map取得とバインドを確認する。
   * What: 列別名とNULL、入力の文字列リテラルを保持する。
   */
  @Test
  void mapRowsRetainAliasesNullAndLiteralBoundValues() {
    String literal = "案件' OR TRUE --";
    var rows =
        dataAccess.selectMaps(
            "select ?::text as \"projectName\", null::integer as \"minutes\"", literal);
    assertEquals(1, rows.size());
    assertEquals(literal, rows.get(0).get("projectName"));
    assertTrue(rows.get(0).containsKey("minutes"));
    assertNull(rows.get(0).get("minutes"));
    assertTrue(dataAccess.selectMaps("select 1 where false").isEmpty());
  }

  /**
   * 概要: 単一値取得の契約を確認する。
   * What: 行数の違反を例外とし、SQL NULLを保持する。
   */
  @Test
  void scalarRequiresOneRowAndPreservesSqlNull() {
    assertEquals(9, dataAccess.selectValue("select ?::integer", Integer.class, 9));
    assertNull(dataAccess.selectValue("select null::integer", Integer.class));
    assertThrows(
        EmptyResultDataAccessException.class,
        () -> dataAccess.selectValue("select 1 where false", Integer.class));
    assertThrows(
        IncorrectResultSizeDataAccessException.class,
        () -> dataAccess.selectValue("select n from (values (1),(2)) as v(n)", Integer.class));
  }

  /**
   * 概要: 更新件数の契約を確認する。
   * What: 0件を含む影響行数をそのまま返す。
   */
  @Test
  void writesReturnAffectedRowsIncludingZero() {
    dataAccess.executeUpdate(
        "create temporary table component_test (item_id text primary key, item_name text, display_order integer, enabled boolean) on commit drop");
    String id = "DA-" + UUID.randomUUID().toString().substring(0, 8);
    assertEquals(
        1,
        dataAccess.executeUpdate(
            "insert into component_test(item_id,item_name,display_order,enabled) values(?,?,?,?)",
            id,
            "共通部品テスト-" + id,
            0,
            true));
    assertEquals(
        1, dataAccess.executeUpdate("update component_test set enabled=false where item_id=?", id));
    assertFalse(
        dataAccess.selectValue(
            "select enabled from component_test where item_id=?", Boolean.class, id));
    assertEquals(
        0,
        dataAccess.executeUpdate(
            "update component_test set enabled=false where item_id=?", "missing"));
    assertEquals(1, dataAccess.executeUpdate("delete from component_test where item_id=?", id));
    assertEquals(0, dataAccess.executeUpdate("delete from component_test where item_id=?", id));
  }

  /**
   * 概要: SQL障害の伝播を確認する。
   * What: JdbcTemplateの変換済み例外を握りつぶさず返す。
   */
  @Test
  void sqlFailuresAreTranslatedAndPropagated() {
    assertThrows(BadSqlGrammarException.class, () -> dataAccess.selectMaps("select from"));
  }
}
