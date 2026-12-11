package com.iran.media;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CloudinarySignerTest {

    /** The worked example from Cloudinary's "generating authentication signatures" docs. */
    @Test
    void matchesCloudinaryDocumentationExample() {
        String signature = CloudinarySigner.sign(Map.of(
                "timestamp", "1315060510",
                "public_id", "sample_image",
                "eager", "w_400,h_300,c_pad|w_260,h_200,c_crop"), "abcd");
        assertThat(signature).isEqualTo("bfd09f95f331f558cbd1320e67aa8d488770583e");
    }
}
