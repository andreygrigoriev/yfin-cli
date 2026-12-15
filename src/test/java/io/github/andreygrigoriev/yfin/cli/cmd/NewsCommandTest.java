package io.github.andreygrigoriev.yfin.cli.cmd;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.andreygrigoriev.yfin.cli.testing.CliResult;
import io.github.andreygrigoriev.yfin.cli.testing.CliRunner;
import io.github.andreygrigoriev.yfin.cli.testing.Golden;
import io.github.andreygrigoriev.yfin.spi.HttpRequest;
import org.junit.jupiter.api.Test;

/**
 * {@code news} posts a GraphQL query to Yahoo's news API ({@value CliRunner#NEWS_HOST}), one
 * request per symbol with the symbol in the body; {@link CliRunner#news} serves each symbol its
 * fixture. The library fixtures are recorded live: {@code news/aapl}, {@code news/unknown} (no
 * articles) and {@code news/graphql-error} (Yahoo's error for a bad list).
 */
class NewsCommandTest {
    private final CliRunner cli = new CliRunner();

    @Test
    void stream() {
        cli.news("AAPL", "news/aapl.json");
        Golden.assertMatches(cli.run("news", "AAPL"), "news/normal.table");
        Golden.assertMatches(cli.run("news", "AAPL", "--format", "json"), "news/normal.json");
        Golden.assertMatches(cli.run("news", "AAPL", "--format", "csv"), "news/normal.csv");
    }

    @Test
    void countAndTabReachTheRequest() {
        cli.news("AAPL", "news/unknown.json");
        assertThat(cli.run("news", "AAPL", "--count", "25", "--tab", "press-releases")
                        .exitCode())
                .isZero();
        HttpRequest request = cli.transport().requests().stream()
                .filter(r -> CliRunner.NEWS_HOST.equals(r.uri().getHost()))
                .findFirst()
                .orElseThrow();
        assertThat(request.bodyAsString().orElseThrow())
                .contains("finance-US-en-US-ticker-pressrelease")
                .contains("\"mlRecsFirst\":25");
    }

    @Test
    void severalSymbols() {
        cli.news("AAPL", "news/aapl.json").news("ZZZZNOTREAL", "news/unknown.json");
        Golden.assertMatches(cli.run("news", "AAPL", "ZZZZNOTREAL", "--count", "3"), "news/multi.table");
        Golden.assertMatches(
                cli.run("news", "AAPL", "ZZZZNOTREAL", "--count", "3", "--format", "json"), "news/multi.json");
    }

    @Test
    void empty() {
        cli.news("AAPL", "news/unknown.json");
        Golden.assertMatches(cli.run("news", "AAPL"), "news/empty.table");
        Golden.assertMatches(cli.run("news", "AAPL", "--format", "json"), "news/empty.json");
        Golden.assertMatches(cli.run("news", "AAPL", "--format", "csv"), "news/empty.csv");
    }

    @Test
    void errorFailsOnlyThatSymbol() {
        cli.news("AAPL", "news/aapl.json").news("MSFT", "news/graphql-error.json");
        Golden.assertMatches(cli.run("news", "AAPL", "MSFT", "--count", "1"), "news/graphql-error.table");
        Golden.assertMatches(
                cli.run("news", "AAPL", "MSFT", "--count", "1", "--format", "json"), "news/graphql-error.json");
    }

    @Test
    void countMustBePositive() {
        CliResult result = cli.run("news", "AAPL", "--count", "0");
        assertThat(result.exitCode()).isEqualTo(2);
        assertThat(result.err()).contains("--count must be at least 1");
        assertThat(cli.transport().requests()).isEmpty();
    }

    @Test
    void unknownTabIsUsageError() {
        CliResult result = cli.run("news", "AAPL", "--tab", "gossip");
        assertThat(result.exitCode()).isEqualTo(2);
        assertThat(result.err()).contains("news, all, press-releases");
    }
}
