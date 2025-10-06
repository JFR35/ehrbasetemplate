package ehrbase.config;

import lombok.extern.slf4j.Slf4j;
import org.apache.http.auth.AuthScope;
import org.apache.http.auth.UsernamePasswordCredentials;
import org.apache.http.client.CredentialsProvider;
import org.apache.http.client.HttpClient;
import org.apache.http.impl.client.BasicCredentialsProvider;
import org.apache.http.impl.client.HttpClients;
import org.ehrbase.openehr.sdk.client.openehrclient.OpenEhrClient;
import org.ehrbase.openehr.sdk.client.openehrclient.OpenEhrClientConfig;
import org.ehrbase.openehr.sdk.client.openehrclient.defaultrestclient.DefaultRestClient;
import org.ehrbase.openehr.sdk.webtemplate.templateprovider.FileBasedTemplateProvider;
import org.ehrbase.openehr.sdk.webtemplate.templateprovider.TemplateProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.File;
import java.net.URI;
import java.util.Arrays;

@Slf4j
@Configuration
public class EhrBaseConfig {

    @Value("${ehrbase.url}")
    private String ehrBaseUrl;

    @Value("${ehrbase.username}")
    private String ehrBaseUsername;

    @Value("${ehrbase.password}")
    private String ehrBasePassword;

    @Value("${ehrbase.templates.path}")
    private String templatePath;

    @Bean
    public TemplateProvider templateProvider() {
        File templateDirectory = new File(templatePath);

        log.info("Verifying template directory: {}", templatePath);

        if (!templateDirectory.exists() || !templateDirectory.isDirectory()) {
            throw new RuntimeException("Invalid template directory: " + templatePath);
        }

        log.info("Template directory contents: {}", Arrays.toString(templateDirectory.list()));

        FileBasedTemplateProvider provider = new FileBasedTemplateProvider(templateDirectory.toPath());

        String testTemplateId = "Presion Sanguinea";
        boolean found = provider.find(testTemplateId).isPresent();
        log.info("Template '{}' found: {}", testTemplateId, found);

        if (!found) {
            log.warn("Template '{}' no fue cargado. Revisa el path o el template_id.", testTemplateId);
        }

        return provider;
    }

    @Bean
    public HttpClient httpClient() {
        // Configurar credenciales para Basic Auth
        CredentialsProvider credentialsProvider = new BasicCredentialsProvider();
        credentialsProvider.setCredentials(
                AuthScope.ANY,
                new UsernamePasswordCredentials(ehrBaseUsername, ehrBasePassword)
        );

        // Crear HttpClient con autenticación básica
        return HttpClients.custom()
                .setDefaultCredentialsProvider(credentialsProvider)
                .build();
    }

    @Bean
    public OpenEhrClient openEhrClient(TemplateProvider templateProvider, HttpClient httpClient) {
        try {
            // El SDK espera la URL completa incluyendo /ehrbase
            URI uri = URI.create(ehrBaseUrl);
            if (!uri.getScheme().equals("http") && !uri.getScheme().equals("https")) {
                throw new IllegalArgumentException("Invalid URL scheme: " + ehrBaseUrl);
            }

            log.info("Connecting to EHRBase at: {}", ehrBaseUrl);
            log.info("Using credentials: {}", ehrBaseUsername);
            log.info("Full URI for SDK: {}", uri);

            // Crear configuración con la URL completa
            OpenEhrClientConfig config = new OpenEhrClientConfig(uri);

            // Crear cliente con HttpClient y TemplateProvider
            DefaultRestClient client = new DefaultRestClient(config, templateProvider, httpClient);

            log.info("OpenEhrClient initialized successfully");

            return client;
        } catch (Exception e) {
            log.error("Failed to initialize OpenEhrClient", e);
            throw new RuntimeException("Failed to initialize EHR client: " + e.getMessage(), e);
        }
    }
}