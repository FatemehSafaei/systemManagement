package org.example.systemmanagement.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.mail")
public class AppMailProperties {

    /** When true and SMTP is configured, send real emails. */
    private boolean enabled = false;

    private String from = "noreply@localhost";

    /** Public app URL used in reset links, e.g. http://localhost:8080 */
    private String publicBaseUrl = "http://localhost:8080";

    /**
     * When mail cannot be sent, include the reset link in the API response
     * so local/dev still works. Keep false in production.
     */
    private boolean exposeResetLinkWhenMailFails = true;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getFrom() {
        return from;
    }

    public void setFrom(String from) {
        this.from = from;
    }

    public String getPublicBaseUrl() {
        return publicBaseUrl;
    }

    public void setPublicBaseUrl(String publicBaseUrl) {
        this.publicBaseUrl = publicBaseUrl;
    }

    public boolean isExposeResetLinkWhenMailFails() {
        return exposeResetLinkWhenMailFails;
    }

    public void setExposeResetLinkWhenMailFails(boolean exposeResetLinkWhenMailFails) {
        this.exposeResetLinkWhenMailFails = exposeResetLinkWhenMailFails;
    }
}
