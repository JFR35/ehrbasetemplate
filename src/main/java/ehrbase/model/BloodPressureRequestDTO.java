package ehrbase.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BloodPressureRequestDTO implements Serializable {

    @NotBlank(message = "Patient ID is required")
    private String patientId;

    @NotBlank(message = "Location is required")
    private String location;

    @NotBlank(message = "Composer name is required")
    private String composerName;

    @NotNull(message = "Measurement time is required")
    private LocalDateTime measurementTime;

    @NotNull(message = "Systolic value is required")
    private Double systolic;

    @NotNull(message = "Diastolic value is required")
    private Double diastolic;

    @PositiveOrZero(message = "Mean arterial pressure must be positive or zero")
    private Double meanArterialPressure;
}
