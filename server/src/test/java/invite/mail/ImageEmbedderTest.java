package invite.mail;

import com.github.tomakehurst.wiremock.http.Fault;
import invite.WireMockExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Optional;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImageEmbedderTest {

    @RegisterExtension
    WireMockExtension mockServer = new WireMockExtension(8093);

    @Test
    void fetchImage() {
        byte[] pngBytes = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
        stubFor(get(urlPathEqualTo("/logo.png")).willReturn(aResponse()
                .withHeader("Content-Type", "image/png")
                .withBody(pngBytes)));

        Optional<EmbeddedImage> image = ImageEmbedder.fetchImage("http://localhost:8093/logo.png");

        assertTrue(image.isPresent());
        assertEquals("image/png", image.get().contentType());
        assertArrayEquals(pngBytes, image.get().content());
        verify(getRequestedFor(urlPathEqualTo("/logo.png")));
    }

    @Test
    void fetchImageReturnsEmptyWhenImageExceedsMaxSize() {
        // One byte over the 1 MB MAX_IMAGE_BYTES cap
        byte[] oversizedBody = new byte[1024 * 1024 + 1];
        stubFor(get(urlPathEqualTo("/huge.png")).willReturn(aResponse()
                .withHeader("Content-Type", "image/png")
                .withBody(oversizedBody)));

        Optional<EmbeddedImage> image = ImageEmbedder.fetchImage("http://localhost:8093/huge.png");

        assertTrue(image.isEmpty());
        verify(getRequestedFor(urlPathEqualTo("/huge.png")));
    }

    @Test
    void fetchImageReturnsEmptyOnBodyReadFailure() {
        stubFor(get(urlPathEqualTo("/broken.png")).willReturn(aResponse()
                .withFault(Fault.MALFORMED_RESPONSE_CHUNK)));

        Optional<EmbeddedImage> image = ImageEmbedder.fetchImage("http://localhost:8093/broken.png");

        assertTrue(image.isEmpty());
        verify(getRequestedFor(urlPathEqualTo("/broken.png")));
    }

    @Test
    void fetchImageReturnsEmptyOnFailure() {
        Optional<EmbeddedImage> image = ImageEmbedder.fetchImage("not a url");

        assertTrue(image.isEmpty());
    }

    @Test
    void fetchImageReturnsEmptyForSvg() {
        stubFor(get(urlPathEqualTo("/logo.svg")).willReturn(aResponse()
                .withHeader("Content-Type", "image/svg+xml")
                .withBody("<svg xmlns=\"http://www.w3.org/2000/svg\"/>")));

        assertTrue(ImageEmbedder.fetchImage("http://localhost:8093/logo.svg").isEmpty());
        verify(getRequestedFor(urlPathEqualTo("/logo.svg")));
    }

    @Test
    void fetchImageReturnsEmptyWhenUrlIsMissing() {
        assertTrue(ImageEmbedder.fetchImage(null).isEmpty());
    }
}
