package ehrbase.controller;

import ehrbase.model.BloodPressureRequestDTO;
import ehrbase.presionsanguineacomposition.PresionSanguineaComposition;
import ehrbase.service.EhrBaseService;
import ehrbase.shared.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/v1/blood-pressure")
public class BloodPressureController {

    private final EhrBaseService ehrBaseService;

    public BloodPressureController(EhrBaseService ehrBaseService) {
        this.ehrBaseService = ehrBaseService;
    }

    /** Crear una nueva composición */
    @PostMapping
    public ResponseEntity<Map<String, String>> createBloodPressureMeasurement(
            @Valid @RequestBody BloodPressureRequestDTO requestDTO,
            @RequestParam(required = false) String ehrId) {

        String compositionId = ehrBaseService.createBloodPressureComposition(requestDTO, ehrId);

        Map<String, String> response = new HashMap<>();
        response.put("compositionId", compositionId);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    /** Recuperar composición */
    @GetMapping("/{ehrId}/composition/{compositionId}")
    public ResponseEntity<ApiResponse<PresionSanguineaComposition>> getBloodPressureComposition(
            @PathVariable String ehrId,
            @PathVariable String compositionId) {
        try {
            Optional<PresionSanguineaComposition> composition = ehrBaseService.getBloodPressureComposition(ehrId, compositionId);
            return composition.map(c -> ResponseEntity.ok(ApiResponse.success(c)))
                    .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                            .body(ApiResponse.error("Composition not found")));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("Invalid ehrId or compositionId: " + e.getMessage()));
        }
    }

    /** Verificar conexión a EHRbase */
    @GetMapping("/verify-ehrbase")
    public ResponseEntity<String> verifyEhrbaseConnection() {
        if (ehrBaseService.verifyConnection()) {
            return ResponseEntity.ok("Connection to EHRbase successful!");
        } else {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Failed to connect to EHRbase.");
        }
    }

    /** Consulta historial de presión arterial */
    @GetMapping("/{ehrId}/history")
    public ResponseEntity<List<Map<String, Object>>> getBloodPressureHistory(@PathVariable String ehrId) {
        try {
            return ResponseEntity.ok(ehrBaseService.queryBloodPressureHistory(ehrId));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
    }
}