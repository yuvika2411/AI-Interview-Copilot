package com.aiinterview.copilot.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.aiinterview.copilot.repository.UserRepository;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

class AccountFeatureTests {
    @Test
    void unconfiguredGoogleLoginDoesNotCreateAccounts() {
        var users = mock(UserRepository.class);
        var signIn = new GoogleSignIn("", users, mock(JwtService.class), mock(PasswordEncoder.class));
        assertThatThrownBy(() -> signIn.login(new GoogleSignIn.Request("test")))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        verifyNoInteractions(users);
    }

    @Test
    void acceptsSmallJpegAndRejectsOversizedOrNonImageContent() throws Exception {
        assertThat(ProfilePhoto.validated(jpeg(32))).startsWith("data:image/jpeg;base64,");
        assertThat(ProfilePhoto.validated("")).isNull();
        assertThatThrownBy(() -> ProfilePhoto.validated(jpeg(321))).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> ProfilePhoto.validated("data:image/jpeg;base64,bm90IGEgSlBFRw=="))
                .isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> ProfilePhoto.validated("data:image/svg+xml;base64,PHN2Zz4="))
                .isInstanceOf(ResponseStatusException.class);
    }

    private String jpeg(int width) throws Exception {
        var output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, 16, BufferedImage.TYPE_INT_RGB), "jpeg", output);
        return "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(output.toByteArray());
    }
}
