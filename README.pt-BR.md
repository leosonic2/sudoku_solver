# Sudoku solver

[English](README.md) | [Português (Brasil)](README.pt-BR.md) | [Español](README.es.md)

Gerador e jogo de Sudoku com um solucionador de programação linear e branch-and-bound baseado no Apache Commons Math.
A interface Vue e a API REST são empacotadas em uma única aplicação Spring Boot.

## Requisitos e build

- JDK 25; configure `JAVA_HOME` para o JDK.
- Acesso à internet no primeiro build para obter as dependências do Maven.
- Para os testes de frontend, Google Chrome ou Chromium e um ChromeDriver compatível.
  O Selenium Manager pode baixar um driver no primeiro uso, o que exige acesso
  à internet. Como alternativa, informe o caminho de um driver instalado com
  `-Dwebdriver.chrome.driver=C:\path\to\chromedriver.exe`. Os testes falham com
  uma explicação se o navegador ou o driver não estiver disponível; `-DskipTests`
  ignora os testes.

No Windows, a partir da raiz do projeto:

```powershell
.\mvnw.cmd clean package
java -jar target\sudoku-solver.jar
```

Abra `http://localhost:8080`. Também é possível usar Maven 3.6.3 ou superior com
`mvn clean package`. O Maven empacota o frontend pronto para o navegador e o
WebJar do Vue, além de executar os testes de backend e frontend. Node.js e npm
não são necessários. Para executar somente os testes:

```powershell
.\mvnw.cmd test
```

`-DskipTests` ignora os testes, mas ainda empacota o frontend:

```powershell
.\mvnw.cmd package -DskipTests
```

Execute diretamente a partir do código-fonte com `.\mvnw.cmd spring-boot:run`.
Para servir diretamente as alterações dos recursos de frontend durante o desenvolvimento:

```powershell
.\mvnw.cmd spring-boot:run -Dspring-boot.run.addResources=true
```

Edite os arquivos em `src\main\resources\static` e atualize o navegador.
Alterações em Java exigem recompilar e reiniciar a aplicação.

## Limites

Todos os limites devem ser positivos. Sobrescreva-os com propriedades do Spring Boot, por exemplo:

```powershell
java -jar target\sudoku-solver.jar --sudoku.solver.timeout-ms=30000 --sudoku.solver.max-nodes=10000 --sudoku.solver.max-iterations=100000 --sudoku.solver.worker-max-heap-mb=512 --sudoku.generator.timeout-ms=10000
```

| Propriedade | Padrão | Significado |
| --- | ---: | --- |
| `sudoku.solver.timeout-ms` | 30000 | Limite de tempo real para uma busca, incluindo a inicialização do processo. |
| `sudoku.solver.max-nodes` | 10000 | Número máximo de nós de branch-and-bound por busca. |
| `sudoku.solver.max-iterations` | 100000 | Número máximo de iterações do simplex por relaxação. |
| `sudoku.solver.worker-max-heap-mb` | 512 | Heap máximo de um processo do solucionador, em megabytes. Esgotá-lo é informado como erro de limite. |
| `sudoku.generator.timeout-ms` | 10000 | Limite de tempo real compartilhado por uma requisição de geração e suas verificações de unicidade. |

Uma verificação de unicidade inconclusiva nunca é tratada como prova. A geração
retorna o último tabuleiro com unicidade comprovada se uma verificação posterior
exceder o prazo; se não houver remoção verificada, retorna um erro de limite.
Cada busca é executada em um processo separado do solucionador; uma requisição
de geração reutiliza um único processo em todas as suas verificações de unicidade.
Os processos do solucionador são encerrados quando seu prazo de tempo real expira.

## API

Os dois endpoints usam JSON e caminhos relativos na origem da aplicação. Os
tamanhos são inteiros de 2 a 16; os tabuleiros são matrizes quadradas com
inteiros de 0 a N, em que 0 representa vazio. `boxRows` é o maior divisor de N
que não excede sua raiz quadrada, e `boxCols` é N dividido por `boxRows`. Por
exemplo, 6 usa regiões de 2 por 3. Tamanhos primos usam regiões de 1 por N e
formam quadrados latinos.

### `POST /api/sudoku/generate`

Requisição:

```json
{"size":4}
```

Exemplo de resposta (a solução nunca é incluída):

```json
{"size":4,"boxRows":2,"boxCols":2,"puzzle":[[0,2,3,4],[3,4,1,2],[2,1,4,3],[4,3,2,1]]}
```

### `POST /api/sudoku/solve`

`puzzle` contém as pistas originais; `current` contém essas mesmas pistas e as
entradas do jogador, que também são fixas durante a resolução.

```json
{"size":4,"boxRows":2,"boxCols":2,"puzzle":[[1,0,0,4],[0,4,1,0],[0,1,4,0],[4,0,0,1]],"current":[[1,0,0,4],[0,4,1,0],[0,1,4,0],[4,0,0,1]]}
```

Exemplo de resposta:

```json
{"solution":[[1,2,3,4],[3,4,1,2],[2,1,4,3],[4,3,2,1]],"solveTimeMs":152,"nodesExplored":1}
```

`solveTimeMs` é o tempo decorrido em milissegundos; `nodesExplored` conta os
nós explorados pelo solucionador. Ambos são não negativos.

### Erros

Os erros contêm os campos de texto `code` e `message`, por exemplo:

```json
{"code":"INFEASIBLE","message":"Your current entries make the puzzle unsolvable"}
```

| HTTP | Código | Significado |
| --- | --- | --- |
| 400 | `INVALID_REQUEST` | JSON, tamanho, dimensões de região, formato ou valores do tabuleiro inválidos, ou pista alterada ou apagada. |
| 422 | `INFEASIBLE` | As entradas atuais não têm solução válida. |
| 504 | `LIMIT_REACHED` | Um limite do solucionador foi atingido ou a geração não conseguiu comprovar um tabuleiro utilizável no prazo. |
| 500 | `INTERNAL_ERROR` | Ocorreu uma falha interna inesperada. |
