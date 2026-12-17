package ku.restaurant.dto;

import jakarta.validation.constraints.NotBlank;

// Lab 9: carries the Google ID token from the frontend
public class GoogleAuthRequest {

    @NotBlank(message = "Credential is mandatory")
    private String credential;

    public String getCredential() {
        return credential;
    }

    public void setCredential(String credential) {
        this.credential = credential;
    }
}
