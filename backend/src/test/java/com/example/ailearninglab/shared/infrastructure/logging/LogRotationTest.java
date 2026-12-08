/**
 * 概要: ログ設定と日次の保存期間を確認する。
 * What: SQLログ無効と7日履歴のローテーション・削除を検証する。
 */
package com.example.ailearninglab.shared.infrastructure.logging;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.encoder.PatternLayoutEncoder;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.rolling.DefaultTimeBasedFileNamingAndTriggeringPolicy;
import ch.qos.logback.core.rolling.RollingFileAppender;
import ch.qos.logback.core.rolling.TimeBasedRollingPolicy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Element;

class LogRotationTest {
  @TempDir Path directory;

  /**
   * 概要: SQLログの設定を確認する。
   * What: SQL本文・バインド値のログ出力が無効になっている。
   */
  @Test
  void sqlAndBindLoggersAreDisabled() throws Exception {
    var factory = DocumentBuilderFactory.newInstance();
    factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
    try (var source = getClass().getResourceAsStream("/logback-spring.xml")) {
      var nodes = factory.newDocumentBuilder().parse(source).getElementsByTagName("logger");
      var configured = new java.util.HashMap<String, String>();
      for (int i = 0; i < nodes.getLength(); i++) {
        var setting = (Element) nodes.item(i);
        configured.put(setting.getAttribute("name"), setting.getAttribute("level"));
      }
      for (String name :
          java.util.List.of(
              "org.hibernate.SQL",
              "org.hibernate.orm.jdbc.bind",
              "org.springframework.jdbc.core",
              "org.hibernate.engine.jdbc.spi.SqlExceptionHelper")) {
        assertEquals("OFF", configured.get(name), name);
      }
    }
  }

  /**
   * 概要: ログ保存期間を確認する。
   * What: 設定した日次ローテーションと7日履歴削除が機能する。
   */
  @Test
  void configuredDailyPolicyRotatesAndCleansSevenDayHistory() throws Exception {
    Element policySettings;
    try (var source = getClass().getResourceAsStream("/logback-spring.xml")) {
      var factory = DocumentBuilderFactory.newInstance();
      factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
      policySettings =
          (Element)
              factory
                  .newDocumentBuilder()
                  .parse(source)
                  .getElementsByTagName("rollingPolicy")
                  .item(0);
    }
    assertEquals(TimeBasedRollingPolicy.class.getName(), policySettings.getAttribute("class"));
    int history =
        Integer.parseInt(
            policySettings.getElementsByTagName("maxHistory").item(0).getTextContent());
    boolean clean =
        Boolean.parseBoolean(
            policySettings.getElementsByTagName("cleanHistoryOnStart").item(0).getTextContent());
    assertEquals(7, history);
    assertTrue(clean);
    String pattern =
        policySettings
            .getElementsByTagName("fileNamePattern")
            .item(0)
            .getTextContent()
            .replace("${LOG_DIRECTORY}", directory.toString());
    var now = ZonedDateTime.now(ZoneId.of("Asia/Tokyo"));
    Path expired = directory.resolve("application." + now.minusDays(8).toLocalDate() + ".log.gz");
    Path retained = directory.resolve("application." + now.minusDays(2).toLocalDate() + ".log.gz");
    Files.writeString(expired, "old");
    Files.writeString(retained, "recent");
    var context = new LoggerContext();
    context.setMDCAdapter(new ch.qos.logback.classic.util.LogbackMDCAdapter());
    context.start();
    var appender = new RollingFileAppender<ILoggingEvent>();
    appender.setContext(context);
    appender.setFile(directory.resolve("application.log").toString());
    var encoder = new PatternLayoutEncoder();
    encoder.setContext(context);
    encoder.setPattern("%msg%n");
    encoder.start();
    appender.setEncoder(encoder);
    var policy = new TimeBasedRollingPolicy<ILoggingEvent>();
    policy.setContext(context);
    policy.setParent(appender);
    policy.setFileNamePattern(pattern);
    policy.setMaxHistory(history);
    policy.setCleanHistoryOnStart(clean);
    var clock = new DefaultTimeBasedFileNamingAndTriggeringPolicy<ILoggingEvent>();
    clock.setCurrentTime(now.toInstant().toEpochMilli());
    policy.setTimeBasedFileNamingAndTriggeringPolicy(clock);
    appender.setRollingPolicy(policy);
    policy.start();
    appender.start();
    assertTrue(policy.isStarted());
    assertTrue(appender.isStarted());
    var logger = context.getLogger("rotation-test");
    logger.setLevel(Level.INFO);
    logger.addAppender(appender);
    try {
      await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertFalse(Files.exists(expired)));
      assertTrue(Files.exists(retained));
      logger.info("before-boundary");
      assertEquals(
          "before-boundary", Files.readString(directory.resolve("application.log")).strip());
      clock.setCurrentTime(
          now.plusDays(1)
              .toLocalDate()
              .atStartOfDay(ZoneId.of("Asia/Tokyo"))
              .toInstant()
              .toEpochMilli());
      logger.info("after-boundary");
      Path archive = directory.resolve("application." + now.toLocalDate() + ".log.gz");
      await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertTrue(Files.exists(archive)));
      assertEquals(
          "after-boundary", Files.readString(directory.resolve("application.log")).strip());
    } finally {
      appender.stop();
      policy.stop();
      encoder.stop();
      context.stop();
    }
  }
}
