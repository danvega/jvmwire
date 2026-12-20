package dev.jvmwire.ingest;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Locale;

public final class FeedUrls {
    private FeedUrls() {}

    public static URI publicUrl(String value) {
        URI uri = URI.create(value);
        String host = uri.getHost();
        if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null || !host.contains(".")
                || host.endsWith(".") || host.toLowerCase(Locale.ROOT).endsWith(".localhost")
                || host.matches("[0-9.]+") || host.contains(":") || uri.getRawUserInfo() != null
                || uri.getRawFragment() != null || (uri.getPort() != -1 && uri.getPort() != 443)
                || value.length() > 2048) {
            throw new IllegalArgumentException("Use a public HTTPS URL without credentials or fragments.");
        }
        return uri;
    }

    // Recheck at request time, including each redirect, because DNS can change after a save.
    public static URI feedUrl(String value) throws UnknownHostException {
        URI uri = publicUrl(value);
        for (InetAddress address : InetAddress.getAllByName(uri.getHost())) {
            if (!isPublic(address)) {
                throw new IllegalArgumentException("This feed points to a non-public address.");
            }
        }
        return uri;
    }

    static boolean isPublic(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || address.isMulticastAddress()) return false;
        byte[] ip = address.getAddress();
        int first = ip[0] & 255;
        int second = ip[1] & 255;
        if (ip.length == 16) return (first & 0xe0) == 0x20;
        return first != 0 && first < 224 && !(first == 100 && second >= 64 && second <= 127)
                && !(first == 198 && (second == 18 || second == 19));
    }
}
