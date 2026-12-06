package invite.mail;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HexFormat;
import java.util.Optional;

public class ImageEmbedder {

    private static final Log LOG = LogFactory.getLog(ImageEmbedder.class);
    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();
    private static final int MAX_IMAGE_BYTES = 1 * 1024 * 1024; // 1 MegaByte

    private ImageEmbedder() {
    }

    /**
     * Fetches a remote image, to be attached inline (cid:) to an email. Mail clients like Gmail strip data: URLs and do
     * not render SVG, therefore only PNG, JPEG and GIF are accepted. The type is determined by the actual content.
     *
     * @param imageUrl the absolute URL of the image to fetch
     * @return the image, or empty if the image cannot be fetched or is not supported by mail clients
     */
    public static Optional<EmbeddedImage> fetchImage(String imageUrl) {
        try {
            HttpRequest request = HttpRequest.newBuilder().uri(URI.create(imageUrl)).build();
            HttpResponse<InputStream> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofInputStream());

            Optional<byte[]> body = readBounded(response.body(), imageUrl);
            if (body.isEmpty()) {
                return Optional.empty();
            }

            Optional<String> contentType = detectContentType(body.get());
            if (contentType.isEmpty()) {
                LOG.warn(String.format("Image at %s is not a PNG, JPEG or GIF (status %s); not used in email",
                        imageUrl, response.statusCode()));
            }
            return contentType.map(type -> new EmbeddedImage(type, body.get()));
        } catch (Exception e) {
            LOG.warn(String.format("Error fetching image from %s: %s", imageUrl, e.getMessage()));
            return Optional.empty();
        }
    }

    private static Optional<byte[]> readBounded(InputStream source, String imageUrl) {
        try (InputStream in = source) {
            byte[] bytes = in.readNBytes(MAX_IMAGE_BYTES + 1);
            if (bytes.length > MAX_IMAGE_BYTES) {
                LOG.warn(String.format("Image at %s exceeds maximum size of %d bytes; aborting download",
                        imageUrl, MAX_IMAGE_BYTES));
                return Optional.empty();
            }
            return Optional.of(bytes);
        } catch (Exception e) {
            LOG.warn(String.format("Error reading image from %s: %s", imageUrl, e.getMessage()));
            return Optional.empty();
        }
    }

    private static Optional<String> detectContentType(byte[] body) {
        String header = HexFormat.of().formatHex(body, 0, Math.min(body.length, 8));
        if (header.startsWith("89504e470d0a1a0a")) {
            return Optional.of("image/png");
        }
        if (header.startsWith("ffd8ff")) {
            return Optional.of("image/jpeg");
        }
        if (header.startsWith("47494638")) {
            return Optional.of("image/gif");
        }
        return Optional.empty();
    }
}
