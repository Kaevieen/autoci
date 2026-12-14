package com.autoci.github;

import java.util.regex.Pattern;

/**
 * A repository name such as {@code octocat/hello-world}.
 *
 * <p>Checked strictly because the parts go into API URLs: a name like
 * {@code a/../../b} must never reach GitHub.
 */
public record GitHubRepository(String owner, String name) {

    private static final Pattern OWNER = Pattern.compile("[A-Za-z0-9](?:[A-Za-z0-9-]{0,38})");
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9._-]{1,100}");

    public GitHubRepository {
        if (owner == null || !OWNER.matcher(owner).matches()
                || name == null || !NAME.matcher(name).matches() || name.equals(".") || name.equals("..")) {
            throw new IllegalArgumentException("Not a valid GitHub repository: use owner/name");
        }
    }

    /** Parses "owner/name"; also accepts a https://github.com/owner/name URL. */
    public static GitHubRepository parse(String text) {
        if (text == null) {
            throw new IllegalArgumentException("Not a valid GitHub repository: use owner/name");
        }
        String value = text.strip().replaceFirst("^https://github\\.com/", "").replaceFirst("(\\.git)?/?$", "");
        String[] parts = value.split("/", -1);
        if (parts.length != 2) {
            throw new IllegalArgumentException("Not a valid GitHub repository: use owner/name");
        }
        return new GitHubRepository(parts[0], parts[1]);
    }

    @Override
    public String toString() {
        return owner + "/" + name;
    }
}
