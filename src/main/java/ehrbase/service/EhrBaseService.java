package ehrbase.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nedap.archie.rm.generic.PartyIdentified;
import ehrbase.model.BloodPressureRequestDTO;
import ehrbase.presionsanguineacomposition.PresionSanguineaComposition;
import ehrbase.presionsanguineacomposition.definition.BloodPressureAnyEventPointEvent;
import ehrbase.presionsanguineacomposition.definition.BloodPressureLocationOfMeasurementDvText;
import ehrbase.presionsanguineacomposition.definition.BloodPressureObservation;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.ehrbase.openehr.sdk.client.openehrclient.OpenEhrClient;
import org.ehrbase.openehr.sdk.generator.commons.shareddefinition.Category;
import org.ehrbase.openehr.sdk.generator.commons.shareddefinition.Language;
import org.ehrbase.openehr.sdk.generator.commons.shareddefinition.Setting;
import org.ehrbase.openehr.sdk.generator.commons.shareddefinition.Territory;
import org.ehrbase.openehr.sdk.webtemplate.templateprovider.TemplateProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class EhrBaseService {

    private final OpenEhrClient openEhrClient;
    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private static final String TEMPLATE_ID = "Presion Sanguinea";
    private final Logger logger = LoggerFactory.getLogger(EhrBaseService.class);
    private final TemplateProvider templateProvider;

    @Value("${ehrbase.url}")
    private String ehrBaseUrl;

    @Value("${ehrbase.username}")
    private String ehrBaseUsername;

    @Value("${ehrbase.password}")
    private String ehrBasePassword;

    @PostConstruct
    public void init() {
        try {
            boolean exists = templateProvider.find(TEMPLATE_ID).isPresent();
            if (!exists) {
                logger.warn("Template '{}' no encontrado. Intentando cargarlo automáticamente...", TEMPLATE_ID);

                // Ruta absoluta del template .opt
                String templatePath = "C:/Users/juanf/IdeaProjects/ehrbase/src/main/resources/templates/" + TEMPLATE_ID + ".opt";
                uploadTemplate(templatePath);

                // Reintento verificar
                exists = templateProvider.find(TEMPLATE_ID).isPresent();
                if (!exists) {
                    throw new RuntimeException("Template '" + TEMPLATE_ID + "' no pudo cargarse automáticamente.");
                }

                logger.info("Template '{}' cargado correctamente.", TEMPLATE_ID);
            } else {
                logger.info("Template '{}' ya está cargado.", TEMPLATE_ID);
            }
        } catch (Exception e) {
            throw new RuntimeException("Error inicializando EhrBaseService: " + e.getMessage(), e);
        }
    }


    private void uploadTemplate(String templateFilePath) {
        try {
            Path path = Paths.get(templateFilePath);
            byte[] optBytes = Files.readAllBytes(path);

            HttpHeaders headers = createAuthenticatedHeaders();
            headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);

            HttpEntity<byte[]> request = new HttpEntity<>(optBytes, headers);

            String url = ehrBaseUrl + "/rest/template";
            ResponseEntity<String> response = restTemplate.postForEntity(url, request, String.class);

            if (!response.getStatusCode().is2xxSuccessful()) {
                throw new RuntimeException("Error cargando template: " + response.getBody());
            }

        } catch (Exception e) {
            throw new RuntimeException("Error leyendo o subiendo template: " + e.getMessage(), e);
        }
    }
    public boolean verifyConnection() {
        try {
            String url = ehrBaseUrl + "/rest/openehr/v1/status";
            ResponseEntity<String> response = restTemplate.getForEntity(url, String.class);
            return response.getStatusCode().is2xxSuccessful();
        } catch (Exception e) {
            log.error("EHRbase connection failed", e);
            return false;
        }
    }

    public UUID createPatientEhr(String patientId) {
        UUID ehrId = openEhrClient.ehrEndpoint().createEhr();
        log.info("Created EHR for patient {} with ID {}", patientId, ehrId);
        return ehrId;
    }

    public String createBloodPressureComposition(BloodPressureRequestDTO request, String ehrId) {
        try {
            // Verifica que el template esté registrado justo cuando se usa
            Optional<?> template = templateProvider.find(TEMPLATE_ID);
            if (template.isEmpty()) {
                throw new RuntimeException("Template '" + TEMPLATE_ID + "' no registrado en EHRbase.");
            }

            // Genera UUID del EHR si no está dado
            UUID ehrUUID = ehrId != null ? UUID.fromString(ehrId) : createPatientEhr(request.getPatientId());

            // Construye la composición
            PresionSanguineaComposition composition = buildBloodPressureComposition(request);

            // Guarda la composición en EHRbase
            PresionSanguineaComposition saved = openEhrClient.compositionEndpoint(ehrUUID)
                    .mergeCompositionEntity(composition);

            logger.info("Saved composition with ID: {}", saved.getVersionUid().getValue());
            return saved.getVersionUid().getValue();

        } catch (IllegalArgumentException e) {
            logger.error("Invalid EHR ID: {}", ehrId, e);
            throw new IllegalArgumentException("Invalid EHR ID: " + ehrId, e);
        } catch (Exception e) {
            logger.error("Failed to create blood pressure composition for ehrId {}: {}", ehrId, e.getMessage(), e);
            throw new RuntimeException("Failed to create blood pressure composition", e);
        }
    }

    private PresionSanguineaComposition buildBloodPressureComposition(BloodPressureRequestDTO request) {
        PresionSanguineaComposition composition = new PresionSanguineaComposition();
        composition.setCategoryDefiningCode(Category.EVENT);
        composition.setLanguage(Language.EN);
        composition.setTerritory(Territory.US);
        composition.setSettingDefiningCode(Setting.SECONDARY_MEDICAL_CARE);
        composition.setStartTimeValue(request.getMeasurementTime());
        composition.setLocation(request.getLocation());

        PartyIdentified composer = new PartyIdentified();
        composer.setName(request.getComposerName());
        composition.setComposer(composer);

        BloodPressureObservation observation = new BloodPressureObservation();
        observation.setLanguage(Language.EN);
        observation.setOriginValue(request.getMeasurementTime());

        BloodPressureAnyEventPointEvent event = new BloodPressureAnyEventPointEvent();
        event.setTimeValue(request.getMeasurementTime());
        event.setSystolicMagnitude(request.getSystolic());
        event.setSystolicUnits("mmHg");
        event.setDiastolicMagnitude(request.getDiastolic());
        event.setDiastolicUnits("mmHg");

        if (request.getMeanArterialPressure() != null) {
            event.setPulsePressureMagnitude(request.getMeanArterialPressure());
            event.setPulsePressureUnits("mmHg");
        }

        BloodPressureLocationOfMeasurementDvText location = new BloodPressureLocationOfMeasurementDvText();
        location.setLocationOfMeasurementValue(request.getLocation());
        observation.setLocationOfMeasurement(location);

        observation.setAnyEvent(Collections.singletonList(event));
        composition.setBloodPressure(observation);

        return composition;
    }

    public Optional<PresionSanguineaComposition> getBloodPressureComposition(String ehrId, String compositionId) {
        UUID ehrUUID = UUID.fromString(ehrId);
        UUID compositionUUID = extractCompositionUuid(compositionId);

        return openEhrClient.compositionEndpoint(ehrUUID)
                .find(compositionUUID, PresionSanguineaComposition.class);
    }

    private UUID extractCompositionUuid(String compositionId) {
        String[] parts = compositionId.split("::");
        return UUID.fromString(parts[0]);
    }

    public List<Map<String, Object>> queryBloodPressureHistory(String ehrId) {
        if (ehrId == null || !isValidUUID(ehrId)) {
            throw new IllegalArgumentException("Invalid ehrId: " + ehrId);
        }

        String aqlQuery = "SELECT " +
                "c/context/start_time as measurement_time, " +
                "bp/data[at0001]/events[at0006]/data[at0003]/items[at0004]/value/magnitude as systolic_magnitude, " +
                "bp/data[at0001]/events[at0006]/data[at0003]/items[at0004]/value/units as systolic_unit, " +
                "bp/data[at0001]/events[at0006]/data[at0003]/items[at0005]/value/magnitude as diastolic_magnitude, " +
                "bp/data[at0001]/events[at0006]/data[at0003]/items[at0005]/value/units as diastolic_unit, " +
                "bp/protocol[at0011]/items[at0014]/value/value as location " +
                "FROM EHR e " +
                "CONTAINS COMPOSITION c " +
                "CONTAINS OBSERVATION bp[openEHR-EHR-OBSERVATION.blood_pressure.v2] " +
                "WHERE e/ehr_id/value = '" + ehrId + "' " +
                "ORDER BY c/context/start_time DESC";

        HttpHeaders headers = createAuthenticatedHeaders();
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));

        Map<String, String> requestBody = new HashMap<>();
        requestBody.put("q", aqlQuery);

        HttpEntity<Map<String, String>> request = new HttpEntity<>(requestBody, headers);
        String queryUrl = ehrBaseUrl + "/rest/openehr/v1/query/aql";

        ResponseEntity<String> response = restTemplate.postForEntity(queryUrl, request, String.class);
        List<Map<String, Object>> results = new ArrayList<>();

        try {
            JsonNode root = objectMapper.readTree(response.getBody());
            JsonNode rows = root.path("rows");
            if (rows.isArray()) {
                for (JsonNode row : rows) {
                    Map<String, Object> rowMap = new HashMap<>();
                    for (int i = 0; i < row.size(); i++) {
                        rowMap.put("col" + i, row.get(i));
                    }
                    results.add(rowMap);
                }
            }
        } catch (Exception e) {
            log.error("Error parsing AQL result", e);
        }

        return results;
    }

    private boolean isValidUUID(String uuid) {
        try {
            UUID.fromString(uuid);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private HttpHeaders createAuthenticatedHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBasicAuth(ehrBaseUsername, ehrBasePassword);
        return headers;
    }
}
