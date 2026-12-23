package com.intruderalerts.client;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Collapses a server address to a stable identity so subdomains of one network share history:
 * {@code eu.donutsmp.net:25565}, {@code play.donutsmp.net} and {@code donutsmp.net} all map to
 * {@code donutsmp.net}. IP literals are kept whole; singleplayer worlds are keyed by save name.
 */
public final class ServerKey {
    private static final Pattern IPV4 = Pattern.compile("\\d{1,3}(\\.\\d{1,3}){3}");
    // Second-level labels under country TLDs that act as public suffixes (server.co.uk, server.com.br).
    private static final Set<String> COUNTRY_SLDS = Set.of("co", "com", "net", "org", "gov", "edu", "ac", "or", "ne", "go");

    private ServerKey() {
    }

    public static String of(String rawAddress, boolean singleplayer, String worldName) {
        if (singleplayer) {
            return "local:" + (worldName == null ? "" : worldName);
        }
        if (rawAddress == null || rawAddress.isBlank()) {
            return "unknown";
        }
        String host = hostOnly(rawAddress.trim()).toLowerCase(Locale.ROOT);
        while (host.endsWith(".")) {
            host = host.substring(0, host.length() - 1);
        }
        if (host.isEmpty()) {
            return "unknown";
        }
        if (host.indexOf(':') >= 0 || IPV4.matcher(host).matches()) {
            return host;
        }
        String[] labels = host.split("\\.");
        int keep = 2;
        if (labels.length >= 3 && labels[labels.length - 1].length() == 2
                && COUNTRY_SLDS.contains(labels[labels.length - 2])) {
            keep = 3;
        }
        if (labels.length <= keep) {
            return host;
        }
        return String.join(".", Arrays.copyOfRange(labels, labels.length - keep, labels.length));
    }

    private static String hostOnly(String address) {
        // Bracketed IPv6 literal, e.g. "[fe80::1]:25565".
        if (address.startsWith("[")) {
            int end = address.indexOf(']');
            return end > 0 ? address.substring(1, end) : address.substring(1);
        }
        // "host:port" — only strip when there is exactly one colon, so bare IPv6 literals survive.
        int firstColon = address.indexOf(':');
        if (firstColon >= 0 && firstColon == address.lastIndexOf(':')) {
            return address.substring(0, firstColon);
        }
        return address;
    }
}
