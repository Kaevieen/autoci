package com.autoci.generator;

import com.autoci.model.CIConfiguration;

/**
 * Turns a CI configuration into a platform's pipeline file.
 *
 * <p>One implementation per CI platform (GitHub Actions now; GitLab CI or
 * Jenkins later). Implementations must be deterministic: the same
 * configuration always gives the same file.
 */
public interface CIGenerator {

    GeneratedFile generate(CIConfiguration config);
}
