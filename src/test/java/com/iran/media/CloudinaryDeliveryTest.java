package com.iran.media;

import com.iran.media.CloudinaryService.Variant;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CloudinaryDeliveryTest {

    final CloudinaryService cloudinary = new CloudinaryService(new CloudinaryProperties("demo", "key", "secret"));

    @Test
    void urlSignatureMatchesCloudinarysOwnExamples() {
        // From Cloudinary's SDK tests (API secret "b").
        assertThat(CloudinaryService.urlSignature("image.jpg", "b")).isEqualTo("--SjmNDA");
        assertThat(CloudinaryService.urlSignature("c_crop,h_20,w_10/image.jpg", "b")).isEqualTo("Ai4Znfl3");
    }

    @Test
    void protectedFilesGetSignedAuthenticatedAddresses() {
        String url = cloudinary.deliveryUrl(MediaKind.PHOTO, "iran/f/abc", "authenticated", Variant.FULL, null, false);
        String sig = CloudinaryService.urlSignature("f_auto,q_auto/iran/f/abc", "secret");
        assertThat(url).isEqualTo("https://res.cloudinary.com/demo/image/authenticated/s--" + sig + "--/f_auto,q_auto/iran/f/abc");
    }

    @Test
    void oldPublicFilesKeepTheirAddressUntilMoved() {
        assertThat(cloudinary.deliveryUrl(MediaKind.PHOTO, "iran/f/abc", "upload", Variant.THUMB, null, false))
                .isEqualTo("https://res.cloudinary.com/demo/image/upload/c_fill,g_auto,w_400,h_400,f_auto,q_auto/iran/f/abc");
    }

    @Test
    void videosVoiceNotesAndTheDataSaver() {
        assertThat(cloudinary.deliveryUrl(MediaKind.VIDEO, "v", "upload", Variant.THUMB, 200, false))
                .endsWith("/video/upload/so_0,c_fill,w_200,h_200/v.jpg");
        assertThat(cloudinary.deliveryUrl(MediaKind.AUDIO, "a", "upload", Variant.FULL, null, false))
                .endsWith("/video/upload/a.mp3");
        assertThat(cloudinary.deliveryUrl(MediaKind.PHOTO, "p", "upload", Variant.FULL, 600, true))
                .endsWith("/image/upload/c_limit,w_600,f_auto,q_auto:eco/p");
    }

    @Test
    void uploadSignatureCoversTheProtectedType() {
        var open = cloudinary.signUpload(java.util.UUID.randomUUID(), false);
        var closed = cloudinary.signUpload(java.util.UUID.randomUUID(), true);
        assertThat(open.type()).isNull();
        assertThat(closed.type()).isEqualTo("authenticated");
        assertThat(closed.signature()).isEqualTo(CloudinarySigner.sign(java.util.Map.of(
                "folder", closed.folder(), "timestamp", String.valueOf(closed.timestamp()), "type", "authenticated"), "secret"));
    }
}
