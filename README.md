# EhrBaseService

Este servicio es una capa de integración con **EHRbase** usando Spring Boot y el SDK de EHRbase.  
Permite cargar templates, crear composiciones de presión arterial y consultar historiales.

---

## 📦 Estructura

- **EhrBaseService**: Servicio principal para interacción con EHRbase.
- **POJOs generados**: Entidades del OPT (Presion Sanguinea) generadas con el SDK generator.
- **DTOs**: Objetos de transferencia de datos (`BloodPressureRequestDTO`).

---

## ⚙ Configuración

En `application.yml` o `application.properties` configurar:

```yaml
ehrbase:
  url: http://localhost:8089/ehrbase
  username: admin
  password: admin


🚀 Uso
Inicializar

El servicio automáticamente verifica si el template está cargado usando el método init() en el arranque.
Si no está, lo puedes subir de forma programática con uploadTemplate(path).

Ejemplo:

@Autowired
private EhrBaseService ehrBaseService;

@PostConstruct
public void setup() {
    ehrBaseService.uploadTemplate("src/main/resources/templates/presion_sanguinea.opt");
}

Crear Composición de Presión Arterial
BloodPressureRequestDTO request = new BloodPressureRequestDTO();
request.setPatientId("12345");
request.setMeasurementTime(LocalDateTime.now());
request.setSystolic(120);
request.setDiastolic(80);
request.setMeanArterialPressure(93);
request.setLocation("Brazo izquierdo");
request.setComposerName("Dr. Juan");

String compositionId = ehrBaseService.createBloodPressureComposition(request, null);
System.out.println("Composición creada con ID: " + compositionId);

Consultar Composición
Optional<PresionSanguineaComposition> composition =
    ehrBaseService.getBloodPressureComposition(ehrId, compositionId);
composition.ifPresent(c -> System.out.println(c.toString()));

Consultar Historial
List<Map<String, Object>> history = ehrBaseService.queryBloodPressureHistory(ehrId);
history.forEach(System.out::println);

📚 Dependencias

Este proyecto requiere:

Spring Boot

EHRbase SDK

RestTemplate

Jackson

Lombok

💡 Notas

Si ya cargaste el template .opt usando curl, no es necesario usar uploadTemplate() a menos que quieras actualizarlo.

El método init() comprueba si el template existe. Si no lo encuentra, lanza una excepción.

Es recomendable manejar los errores lanzados por EHRbase para asegurar estabilidad.

🔗 Recursos

EHRbase Documentation

EHRbase SDK GitHub

OpenEHR Specifications
