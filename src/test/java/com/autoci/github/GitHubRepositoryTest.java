package com.autoci.github;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class GitHubRepositoryTest {

    @ParameterizedTest
    @ValueSource(strings = {"octocat/hello-world", " octocat/hello-world ", "https://github.com/octocat/hello-world",
            "https://github.com/octocat/hello-world.git", "octocat/hello-world/"})
    void acceptsNamesAndUrls(String text) {
        GitHubRepository repo = GitHubRepository.parse(text);

        assertThat(repo.owner()).isEqualTo("octocat");
        assertThat(repo.name()).isEqualTo("hello-world");
        assertThat(repo).hasToString("octocat/hello-world");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"octocat", "a/b/c", "../etc/passwd", "a/..", "a/.", "-bad/name", "a b/c", "a/b?x=1", "a/b#x"})
    void rejectsAnythingElse(String text) {
        assertThatThrownBy(() -> GitHubRepository.parse(text)).isInstanceOf(IllegalArgumentException.class);
    }
}
