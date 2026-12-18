# Relatório de testes de empréstimos

## Endpoints de empréstimos testados

| Método | Endpoint | Cenários exercitados |
| --- | --- | --- |
| `GET` | `/api/emprestimos/horario` | Consulta da janela de contratação nos limites de abertura e fechamento. |
| `POST` | `/api/emprestimos/simulacoes` | Aprovação, reprovação por renda, comprometimento acumulado, limites de valor e parcelas, e simulação fora do horário sem movimentar saldo. |
| `POST` | `/api/emprestimos` | Contratação, validação do contrato JSON, restrição de horário, confirmação de credenciais, exigência de motivo, crédito na conta escolhida e geração de parcelas. |
| `GET` | `/api/emprestimos` | Listagem dos empréstimos próprios do mais recente ao mais antigo, lista vazia e acesso sem autenticação. |
| `GET` | `/api/emprestimos/{id}` | Consulta de empréstimo próprio, recusa de acesso a empréstimo de outro cliente e verificação do status após a quitação. |
| `GET` | `/api/emprestimos/{id}/parcelas` | Consulta do cronograma, recusa de acesso a parcelas de outro cliente e filtro `pagas=true` após tentativa de pagamento sem saldo. |
| `POST` | `/api/emprestimos/{id}/parcelas/{numero}/pagamento` | Pagamento normal, antecipação de um mês, quitação e recusa por saldo insuficiente, parcela já paga ou empréstimo de outro cliente. |

**A execução da suíte de testes apontou a presença de **10 falhas em quatro regras de negócio**. A API ignorou o comprometimento de renda dos contratos ativos, aceitou contratações com senha incorreta ou ausente, aceitou uma contratação acima de R$ 20 mil sem o informe do campo motivo e cobrou mais
que o valor contratado nos pagamentos normais.**

## Execução

| Classe | Execuções | Aprovadas | Falhas | Ignoradas |
| --- | ---: | ---: | ---: | ---: |
| `EmprestimoApiTest` | 44 | 34 | 10 | 0 |
| `EmprestimoJsonSchemaTest` | 1 | 1 | 0 | 0 |
| **Total** | **45** | **35** | **10** | **0** |


## AUR-150 e AUR-152 — Comprometimento de renda dos empréstimos ativos

A política de crédito exige somar as parcelas dos empréstimos ativos com a parcela proposta. Acima do teto, a simulação deve retornar `200` com `aprovado: false`, e a contratação deve retornar `422`.

| Teste | Cenário de crédito | Esperado | Observado |
| --- | --- | --- | --- |
| [`naoAprovarSimulacaoParcelaExcedeLimiteDaRenda`](../src/test/java/com/db/ar/cristian/aurora_api_test/test/EmprestimoApiTest.java#L143) | Uma parcela ativa de R$ 1.818,77 e outra simulada de R$ 1.818,77. Soma de R$ 3.637,54 para um teto de R$ 2.000,00. | `200`, `aprovado: false` | `200`, `aprovado: true` |
| [`deveSomarParcelasDosEmprestimosAtivos`](../src/test/java/com/db/ar/cristian/aurora_api_test/test/EmprestimoApiTest.java#L363) | Duas parcelas ativas de R$ 957,25 e uma simulada de R$ 574,35. Soma de R$ 2.488,85 para um teto de R$ 2.000,00. | `200`, `aprovado: false` | `200`, `aprovado: true` |
| [`naoDeveContratrarEmprestimoUltrapassandoLimiteDaParcela`](../src/test/java/com/db/ar/cristian/aurora_api_test/test/EmprestimoApiTest.java#L408) | Segunda contratação de R$ 19 mil em 12 vezes. Soma de R$ 3.637,54 para um teto de R$ 2.000,00 na faixa de 20%. | `422` | `201`, segundo empréstimo com status `ATIVO` |
| [`naoDeveContratrarEmprestimoUltrapassandoLimiteDaParcelaRendaAcimaDe15k`](../src/test/java/com/db/ar/cristian/aurora_api_test/test/EmprestimoApiTest.java#L478) | Segunda contratação de R$ 50 mil em 12 vezes. Soma de R$ 9.572,48 para um teto de R$ 8.000,00 na faixa de 50%. | `422` | `201`, segundo empréstimo com status `ATIVO` |


## AUR-152 — Confirmação da senha na contratação

O teste [`deveRecusarCredenciaisDeConfirmacao`](../src/test/java/com/db/ar/cristian/aurora_api_test/test/EmprestimoApiTest.java#L542) falhou em duas linhas do `DataProvider`. Com e-mail correto e senha incorreta, esperava `422` e recebeu `201`. Com e-mail correto e senha ausente, também esperava `422` e recebeu `201`. A linha com e-mail incorreto passou e confirmou a recusa por `422`.

## AUR-152 — Motivo obrigatório acima de R$ 20.000

O teste [`naoDeveContratarEmprestimoAcimaDe20kSemMotivo`](../src/test/java/com/db/ar/cristian/aurora_api_test/test/EmprestimoApiTest.java#L445) solicitou **R$ 21.000,00 em 24 parcelas** com motivo ausente. O esperado era `422`. A API retornou **`201`** e criou o empréstimo com status `ATIVO`. A parcela de R$ 1.135,61 cabia no teto de renda do cliente, isolando a regra do motivo.

## AUR-154 — Pagamento normal acima do valor contratado

O teste [`devePagarParcelaPeloValorContratado`](../src/test/java/com/db/ar/cristian/aurora_api_test/test/EmprestimoApiTest.java#L641) contratou **R$ 10.000,00 em 12 parcelas**, com parcela de **R$ 957,25** e vencimento em 14/01/2027. Nas três execuções, a API respondeu `200`, marcou a parcela como paga e devolveu `antecipada: false`. A divergência foi o valor pago.

| Data de pagamento | Situação | `valorPago` esperado | `valorPago` observado |
| --- | --- | ---: | ---: |
| 13/01/2027 | Um dia antes do vencimento | R$ 957,25 | R$ 1.090,40 |
| 14/01/2027 | No vencimento | R$ 957,25 | R$ 1.090,40 |
| 15/01/2027 | Um dia após o vencimento | R$ 957,25 | R$ 1.090,40 |

O corpo de cada resposta registrou `valor: 957.25` e `valorPago: 1090.40`, uma diferença de **R$ 133,15 por pagamento**.


## Como executar os testes de empréstimos

### Pré-requisitos

- Docker Desktop em execução.
- JDK 21 para executar o projeto `aurora_api_test`.
- PostgreSQL local na porta `5432`, com o banco `aurorabank`, e API na porta `8080`.

> Use um banco dedicado a testes. A suíte executa `TRUNCATE ... CASCADE` nas tabelas de clientes, contas e empréstimos antes e depois da execução.

### 1. Executar a suíte de empréstimos

Em um terminal PowerShell, na raiz de `aurora_api_test`, execute:

```powershell
.\mvnw.cmd -v
.\mvnw.cmd "-Dtest=EmprestimoApiTest,EmprestimoJsonSchemaTest" test
```

O primeiro comando deve mostrar Java 21. O segundo seleciona as duas classes da suíte de empréstimos. Os resultados do Maven ficam em `target/surefire-reports`.

Pelo IntelliJ, importe o `pom.xml`, selecione o JDK 21 e execute o pacote `com.db.ar.cristian.aurora_api_test.test` com uma configuração **TestNG**. Isso executa `EmprestimoApiTest` e `EmprestimoJsonSchemaTest` na mesma suíte.
