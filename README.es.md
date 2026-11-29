# Sudoku solver

[English](README.md) | [Português (Brasil)](README.pt-BR.md) | [Español](README.es.md)

Generador y juego de Sudoku con un solucionador de programación lineal y branch-and-bound basado en Apache Commons Math.
La interfaz Vue y la API REST se empaquetan en una única aplicación Spring Boot.

## Requisitos y compilación

- JDK 25; configure `JAVA_HOME` para apuntar al JDK.
- Acceso a internet en la primera compilación para obtener las dependencias de Maven.
- Para las pruebas del frontend, Google Chrome o Chromium y un ChromeDriver compatible.
  Selenium Manager puede descargar un controlador en el primer uso, lo que requiere
  acceso a internet. Como alternativa, indique la ruta de un controlador instalado con
  `-Dwebdriver.chrome.driver=C:\path\to\chromedriver.exe`. Las pruebas fallan con
  una explicación si el navegador o el controlador no está disponible; `-DskipTests`
  omite las pruebas.

En Windows, desde la raíz del proyecto:

```powershell
.\mvnw.cmd clean package
java -jar target\sudoku-solver.jar
```

Abra `http://localhost:8080`. También puede usar Maven 3.6.3 o posterior con
`mvn clean package`. Maven empaqueta el frontend listo para el navegador y el
WebJar de Vue, y ejecuta las pruebas de backend y frontend. No se requieren
Node.js ni npm. Para ejecutar solo las pruebas:

```powershell
.\mvnw.cmd test
```

`-DskipTests` omite las pruebas, pero sigue empaquetando el frontend:

```powershell
.\mvnw.cmd package -DskipTests
```

Ejecute directamente desde el código fuente con `.\mvnw.cmd spring-boot:run`.
Para servir directamente los cambios de los recursos del frontend durante el desarrollo:

```powershell
.\mvnw.cmd spring-boot:run -Dspring-boot.run.addResources=true
```

Edite los archivos en `src\main\resources\static` y actualice el navegador.
Los cambios en Java requieren recompilar y reiniciar la aplicación.

## Límites

Todos los límites deben ser positivos. Sobrescríbalos con propiedades de Spring Boot, por ejemplo:

```powershell
java -jar target\sudoku-solver.jar --sudoku.solver.timeout-ms=30000 --sudoku.solver.max-nodes=10000 --sudoku.solver.max-iterations=100000 --sudoku.solver.worker-max-heap-mb=512 --sudoku.generator.timeout-ms=10000
```

| Propiedad | Predeterminado | Significado |
| --- | ---: | --- |
| `sudoku.solver.timeout-ms` | 30000 | Límite de tiempo real para una búsqueda, incluido el inicio del proceso. |
| `sudoku.solver.max-nodes` | 10000 | Número máximo de nodos de branch-and-bound por búsqueda. |
| `sudoku.solver.max-iterations` | 100000 | Número máximo de iteraciones del simplex por relajación. |
| `sudoku.solver.worker-max-heap-mb` | 512 | Heap máximo de un proceso del solucionador, en megabytes. Agotarlo se informa como error de límite. |
| `sudoku.generator.timeout-ms` | 10000 | Límite de tiempo real compartido por una solicitud de generación y sus comprobaciones de unicidad. |

Una comprobación de unicidad inconclusa nunca se considera una prueba. La
generación devuelve el último tablero con unicidad comprobada si una
comprobación posterior excede el plazo; si no hay ninguna eliminación
verificada, devuelve un error de límite. Cada búsqueda se ejecuta en un
proceso separado del solucionador; una solicitud de generación reutiliza un
único proceso en todas sus comprobaciones de unicidad. Los procesos del solucionador
terminan cuando vence su plazo de tiempo real.

## API

Ambos endpoints usan JSON y rutas relativas en el origen de la aplicación. Los
tamaños son enteros de 2 a 16; los tableros son matrices cuadradas con enteros
de 0 a N, donde 0 representa vacío. `boxRows` es el mayor divisor de N que no
supera su raíz cuadrada, y `boxCols` es N dividido por `boxRows`. Por ejemplo,
6 usa regiones de 2 por 3. Los tamaños primos usan regiones de 1 por N y forman
cuadrados latinos.

### `POST /api/sudoku/generate`

Solicitud:

```json
{"size":4}
```

Ejemplo de respuesta (la solución nunca se incluye):

```json
{"size":4,"boxRows":2,"boxCols":2,"puzzle":[[0,2,3,4],[3,4,1,2],[2,1,4,3],[4,3,2,1]]}
```

### `POST /api/sudoku/solve`

`puzzle` contiene las pistas originales; `current` contiene esas mismas pistas
y las entradas del jugador, que también son fijas durante la resolución.

```json
{"size":4,"boxRows":2,"boxCols":2,"puzzle":[[1,0,0,4],[0,4,1,0],[0,1,4,0],[4,0,0,1]],"current":[[1,0,0,4],[0,4,1,0],[0,1,4,0],[4,0,0,1]]}
```

Ejemplo de respuesta:

```json
{"solution":[[1,2,3,4],[3,4,1,2],[2,1,4,3],[4,3,2,1]],"solveTimeMs":152,"nodesExplored":1}
```

`solveTimeMs` es el tiempo transcurrido en milisegundos; `nodesExplored` cuenta
los nodos explorados por el solucionador. Ambos son no negativos.

### Errores

Los errores contienen los campos de texto `code` y `message`, por ejemplo:

```json
{"code":"INFEASIBLE","message":"Your current entries make the puzzle unsolvable"}
```

| HTTP | Código | Significado |
| --- | --- | --- |
| 400 | `INVALID_REQUEST` | JSON, tamaño, dimensiones de región, forma o valores del tablero no válidos, o pista modificada o borrada. |
| 422 | `INFEASIBLE` | Las entradas actuales no tienen una solución válida. |
| 504 | `LIMIT_REACHED` | Se alcanzó un límite del solucionador o la generación no pudo comprobar un tablero utilizable a tiempo. |
| 500 | `INTERNAL_ERROR` | Se produjo un fallo interno inesperado. |
