/*
 * SPDX-FileCopyrightText: Copyright (c) 2022-2026 Yegor Bugayenko
 * SPDX-License-Identifier: MIT
 */
package org.eolang.xax;

import com.jcabi.xml.XML;
import com.jcabi.xml.XMLDocument;
import com.jcabi.xml.XSLDocument;
import com.yegor256.xsline.Shift;
import com.yegor256.xsline.StClasspath;
import com.yegor256.xsline.StXSL;
import com.yegor256.xsline.TrDefault;
import com.yegor256.xsline.Train;
import com.yegor256.xsline.Xsline;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.yaml.snakeyaml.Yaml;

/**
 * A story parsed from YAML and then processed through XSL
 * stylesheets.
 *
 * @since 0.1.0
 */
public final class XtYaml implements Xtory {

    /**
     * The YAML to work with.
     */
    private final String yaml;

    /**
     * The train to start with.
     */
    private final Train<Shift> train;

    /**
     * The parser to use, when {@code input} is provided in the YAML.
     */
    private final Parser parser;

    /**
     * The XML parsed by {@link #before()}, kept to parse the input once.
     */
    private final Map<String, XML> parsed;

    /**
     * Ctor.
     *
     * @param yml The story in YAML
     */
    public XtYaml(final String yml) {
        this(
            yml,
            input -> {
                throw new UnsupportedOperationException(
                    "Parser is not provided, while YAML doesn't have the 'document' property"
                );
            }
        );
    }

    /**
     * Ctor.
     *
     * @param yml The story in YAML
     * @param prsr The parser to use
     */
    public XtYaml(final String yml, final Parser prsr) {
        this(yml, prsr, new TrDefault<>());
    }

    /**
     * Ctor.
     *
     * @param yml The story in YAML
     * @param prsr The parser to use
     * @param trn The train to start with
     * @since 0.1.1
     */
    public XtYaml(final String yml, final Parser prsr, final Train<Shift> trn) {
        this.yaml = yml;
        this.parser = prsr;
        this.train = trn;
        this.parsed = new ConcurrentHashMap<>(1);
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, Object> map() {
        final Object loaded = new Yaml().load(this.yaml);
        if (loaded == null) {
            throw new IllegalArgumentException(
                "The YAML is empty, while it must be a map"
            );
        }
        if (!(loaded instanceof Map<?, ?>)) {
            throw new IllegalArgumentException(
                String.format(
                    "The YAML must be a map, while it is %s",
                    loaded.getClass().getSimpleName()
                )
            );
        }
        return (Map<String, Object>) loaded;
    }

    @Override
    public XML before() {
        return this.parsed.computeIfAbsent("before", key -> this.parse());
    }

    @Override
    public XML after() {
        return this.xsline().pass(this.before());
    }

    @Override
    public Xsline xsline() {
        Object sheets = this.map().get("sheets");
        if (sheets == null) {
            sheets = Arrays.asList();
        }
        if (!(sheets instanceof Iterable<?>)) {
            throw new IllegalArgumentException(
                "The 'sheets' must be an Iterable"
            );
        }
        Train<Shift> trn = this.train;
        for (final Object item : (Iterable<?>) sheets) {
            if (!(item instanceof String)) {
                throw new IllegalArgumentException(
                    "Each item in 'sheets' must be a String"
                );
            }
            final String sheet = (String) item;
            if (sheet.startsWith("file:")) {
                try {
                    trn = trn.with(
                        new StXSL(
                            new XSLDocument(Paths.get(URI.create(sheet)))
                        )
                    );
                } catch (final IOException ex) {
                    throw new IllegalArgumentException(ex);
                }
            } else {
                trn = trn.with(new StClasspath(sheet));
            }
        }
        return new Xsline(trn);
    }

    @Override
    public Collection<String> asserts() {
        Object asserts = this.map().get("asserts");
        if (asserts == null) {
            asserts = Arrays.asList();
        }
        if (!(asserts instanceof Iterable<?>)) {
            throw new IllegalArgumentException(
                "The 'asserts' must be an Iterable"
            );
        }
        final Collection<String> xpaths = new ArrayList<>(0);
        for (final Object item : (Iterable<?>) asserts) {
            if (!(item instanceof String)) {
                throw new IllegalArgumentException(
                    "Each item in 'asserts' must be a String"
                );
            }
            xpaths.add((String) item);
        }
        return xpaths;
    }

    @SuppressWarnings("PMD.AvoidCatchingGenericException")
    private XML parse() {
        final Object doc = this.map().get("document");
        final XML xml;
        if (doc == null) {
            final Object input = this.map().get("input");
            if (input == null) {
                throw new IllegalArgumentException(
                    "Neither 'document' nor 'input' exists in the YAML"
                );
            }
            try {
                xml = this.parser.parse(input.toString());
                // @checkstyle IllegalCatchCheck (1 line)
            } catch (final Exception ex) {
                throw new IllegalArgumentException(ex);
            }
        } else {
            xml = new XMLDocument(doc.toString());
        }
        return xml;
    }
}
