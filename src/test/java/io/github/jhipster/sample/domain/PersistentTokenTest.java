package io.github.jhipster.sample.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class PersistentTokenTest {

    @Test
    void shouldKeepTheValues() {
        PersistentToken token = new PersistentToken();
        LocalDate tokenDate = LocalDate.of(2017, 3, 23);
        token.setSeries("series");
        token.setTokenValue("token-value");
        token.setTokenDate(tokenDate);
        token.setIpAddress("127.0.0.1");
        token.setUserAgent("Test agent");
        User user = new User();
        token.setUser(user);

        assertThat(token.getSeries()).isEqualTo("series");
        assertThat(token.getTokenValue()).isEqualTo("token-value");
        assertThat(token.getTokenDate()).isEqualTo(tokenDate);
        assertThat(token.getIpAddress()).isEqualTo("127.0.0.1");
        assertThat(token.getUserAgent()).isEqualTo("Test agent");
        assertThat(token.getUser()).isSameAs(user);
    }

    @Test
    void shouldAcceptNoUserAgent() {
        PersistentToken token = new PersistentToken();
        token.setUserAgent(null);
        assertThat(token.getUserAgent()).isNull();
    }

    @Test
    void shouldTruncateALongUserAgent() {
        PersistentToken token = new PersistentToken();
        token.setUserAgent("a".repeat(300));
        assertThat(token.getUserAgent()).hasSize(254);
    }

    @Test
    void shouldBeEqualBySeries() {
        PersistentToken token1 = new PersistentToken();
        token1.setSeries("series1");
        PersistentToken token2 = new PersistentToken();
        token2.setSeries(token1.getSeries());
        assertThat(token1).isEqualTo(token1).isEqualTo(token2).hasSameHashCodeAs(token2);
        token2.setSeries("series2");
        assertThat(token1).isNotEqualTo(token2).isNotEqualTo(new Object());
    }

    @Test
    void shouldDescribeItself() {
        PersistentToken token = new PersistentToken();
        token.setSeries("series");
        token.setIpAddress("127.0.0.1");
        assertThat(token.toString()).contains("series='series'").contains("ipAddress='127.0.0.1'");
    }
}
