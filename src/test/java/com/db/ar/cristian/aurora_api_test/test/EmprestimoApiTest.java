package com.db.ar.cristian.aurora_api_test.test;

import com.db.ar.cristian.aurora_api_test.config.BaseApiTestSetup;
import com.db.ar.cristian.aurora_api_test.factory.ClientFactory;
import com.db.ar.cristian.aurora_api_test.model.ClientRequest;
import com.db.ar.cristian.aurora_api_test.model.EmprestimoRequest;
import com.db.ar.cristian.aurora_api_test.model.SimulacaoEmprestimoRequest;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

public class EmprestimoApiTest extends BaseApiTestSetup {

    @AfterMethod
    public void restaurarRelogio() {
        resetTime();
    }

    @Test(description = "Retorna a lista de emprestimos do cliente autenticado")
    void deveRetornarEmprestimoComSucesso() {
        var spec = cadastrarEAutenticar(ClientFactory.validClientRequest());
        given()
                .spec(spec)
        .when()
                .get("/emprestimos")
        .then()
                .log().ifValidationFails()
                .statusCode(200)
                .body("$", is(notNullValue()));
    }

    @Test(description = "Quando não tiver nenhum cliente autenticado deve retornar erro")
    void naoDeveRetornarNenumaListaDeEmprestimos() {
        given()
            .spec(publicSpec)
        .when()
            .get("/emprestimos")
        .then()
            .log().ifValidationFails()
            .statusCode(401)
            .body("mensagem", is("Autenticação necessária. Informe um token válido"));
    }

    @Test(description = "Quando o cliente atender os requisitos, a simulação deve retornar sucesso")
    void deveRealizarUmaSimulacaoAprovada() {
        var spec = cadastrarEAutenticar(ClientFactory.validClientRequest());
        var valor = 15000f;
        var parcelas = 36;
        var simulacaoRequest = new SimulacaoEmprestimoRequest(valor, parcelas);

        given()
            .spec(spec)
            .body(simulacaoRequest)
        .when()
            .post("/emprestimos/simulacoes")
        .then()
            .log().ifValidationFails()
            .statusCode(200)
            .body("aprovado", is(Boolean.TRUE))
            .body("valor",  is(valor))
            .body("parcelas", is(parcelas))
            .body("taxaMensal", is(0.022f))
            .body("parcelaMaxima", is(1000.00f));
    }

    @Test(description = "Erro ao simular com comprometimento acima de 20% para rendas 15k ou menos")
    void naoDeveRealizarUmaSimulacaoComSucesso() {
        var spec = cadastrarEAutenticar(ClientFactory.validClientRequest());
        var valor = 30000f;
        var parcelas = 36;
        var simulacaoRequest = new SimulacaoEmprestimoRequest(valor, parcelas);

        given()
            .spec(spec)
            .body(simulacaoRequest)
        .when()
            .post("/emprestimos/simulacoes")
        .then()
            .log().ifValidationFails()
            .statusCode(200)
            .body("aprovado", is(Boolean.FALSE))
            .body("motivoReprovacao", is("A parcela ultrapassa 20% da sua renda mensal"))
            .body("valorParcela", is(greaterThan(1000f)));
    }

    @Test(description = "Testa o limite de comprometimento de renda de 20% pra rendas até de 15k")
    void deveRealizarUmaSimulacaoComSucessoRendaAte15k() {
        var spec = cadastrarEAutenticar(ClientFactory.validCustomRendaClientRequest("15000"));

        var valor = 31339.80f; //valor maximo permitido em 12x para uma renda de 15k exatos e 20% de comprometimento
        var parcelas = 12;
        var simulacaoRequest = new SimulacaoEmprestimoRequest(valor, parcelas);

        given()
                .spec(spec)
                .body(simulacaoRequest)
                .log().body()
                .when()
                .post("/emprestimos/simulacoes")
                .then()
                .log().ifValidationFails()
                .statusCode(200)
                .body("aprovado", is(Boolean.TRUE))
                .body("valor", is(simulacaoRequest.valor()))
                .body("parcelas", is(simulacaoRequest.parcelas()))
                .body("valorParcela", is(3000f));
    }


    @Test(description = "Erro ao simular com comprometimento acima de 20% para renda de até 15k exatos")
    void naoDeveRealizarUmaSimulacaoAprovadaNoLimiteDaRenda() {
        var spec = cadastrarEAutenticar(ClientFactory.validCustomRendaClientRequest("15000"));

        var valor = 31339.90f; //valor alguns centavos acima do permitido em 12x para uma renda de 15k exatos
        var parcelas = 12;
        var simulacaoRequest = new SimulacaoEmprestimoRequest(valor, parcelas);

        given()
            .spec(spec)
            .body(simulacaoRequest)
        .when()
            .post("/emprestimos/simulacoes")
        .then()
            .log().ifValidationFails()
            .statusCode(200)
            .body("aprovado", is(Boolean.FALSE))
            .body("motivoReprovacao", is("A parcela ultrapassa 20% da sua renda mensal"))
            .body("valorParcela", is(greaterThan(3000f)))
            .body("parcelaMaxima", is(3000f)); //20% de uma renda de 15k
    }

    //Esse ta falhando
    @Test(description = "Erro ao simular quando tiver empréstimo já contratado")
    void naoAprovarSimulacaoParcelaExcedeLimiteDaRenda() {
        var randomClient = ClientFactory.validCustomRendaClientRequest("10000");
        var customSpec = cadastrarEAutenticar(randomClient);
        var contaId = openAccount(customSpec, TipoConta.CORRENTE);
        var emprestimoRequest = new EmprestimoRequest(contaId, 19000f, 12, randomClient.email(),
                                                      randomClient.senha(), "");
        //contrata um emprestimo de 19k, que compromote boa parte do limite
        contrataEmprestimo(customSpec, emprestimoRequest)
                .statusCode(201);

        //valida que já há um emprestimo
        given()
                .spec(customSpec)
                .when()
                .get("/emprestimos")
                .then()
                .log().all()
                .statusCode(200)
                .body("$", hasSize(1));

        var valor = 19000f; //tenta simular um novo emprestimo de 19k, que deve falhar
        var parcelas = 12;
        var simulacaoRequest = new SimulacaoEmprestimoRequest(valor, parcelas);

        given()
            .spec(customSpec)
            .body(simulacaoRequest)
        .when()
            .post("/emprestimos/simulacoes")
        .then()
            .log().ifValidationFails()
            .statusCode(200)
            .body("aprovado", is(Boolean.FALSE))
            .body("motivoReprovacao", is("A parcela ultrapassa 20% da sua renda mensal"));
    }

    @Test(description = "Testa o limite de comprometimento de renda de 50% pra rendas acima de 15k")
    void deveRealizarUmaSimulacaoComSucessoRendaAlta() {
        var spec = cadastrarEAutenticar(ClientFactory.validCustomRendaClientRequest("15000.02"));

        var valor = 78349.65f; // em 12x é o valor máximo que passaria
        var parcelas = 12;
        var simulacaoRequest = new SimulacaoEmprestimoRequest(valor, parcelas);
        given()
                .spec(spec)
                .body(simulacaoRequest)
                .log().body()
                .when()
                .post("/emprestimos/simulacoes")
                .then()
                .log().ifValidationFails()
                .statusCode(200)
                .body("aprovado", is(Boolean.TRUE))
                .body("valor", is(simulacaoRequest.valor()))
                .body("parcelas", is(simulacaoRequest.parcelas()))
                .body("valorParcela", is(7500.01f));;
    }

    @Test(description = "Testa o limite de comprometimento de renda de 50% pra rendas acimas de 15k")
    void naoDeveRealizarUmaSimulacaoComSucessoRendaAlta() {
        var spec = cadastrarEAutenticar(ClientFactory.validCustomRendaClientRequest("15000.02"));

        var valor = 78349.70f; // em 12x esse valor não deve passar, por algumas moedas...
        var parcelas = 12;
        var simulacaoRequest = new SimulacaoEmprestimoRequest(valor, parcelas);
        given()
                .spec(spec)
                .body(simulacaoRequest)
                .log().body()
                .when()
                .post("/emprestimos/simulacoes")
                .then()
                .log().ifValidationFails()
                .statusCode(200)
                .body("aprovado", is(Boolean.FALSE))
                .body("motivoReprovacao", is("A parcela ultrapassa 50% da sua renda mensal"))
                .body("parcelas", is(simulacaoRequest.parcelas()))
                .body("valorParcela", is(7500.02f))
                .body("parcelaMaxima", is(7500.01f));
    }

    @Test(description = "Simula fora do horário sem movimentar a conta")
    void deveSimularForaDoHorarioSemEfeitos() {
        var cliente = clienteComContaESpec("10000");
        customTime(LocalDateTime.of(2026,12,14, 20, 0, 0), true);

        simularEmprestimo(cliente, 10000f, 12)
                .statusCode(200)
                .body("aprovado", is(true))
                .body("parcelaMaxima", is(2000f))
                .body("motivoReprovacao", nullValue());

        baseGet(cliente.spec(), "/emprestimos").statusCode(200).body("$", hasSize(0));
        validarSaldo(cliente, cliente.contaId(), 0f);
    }

    @DataProvider
    public Object[][] limitesDeHorario() {
        return new Object[][] {
                {7, 59, 59, false},
                {8, 0, 0, true},
                {18, 59, 59, true},
                {19, 0, 0, false}
        };
    }

    @Test(dataProvider = "limitesDeHorario",
            description = "Consulta a janela de contratação nos limites do horário de Brasília")
    void deveConsultarHorario(int hora, int minuto, int segundo, boolean permitido) {
        var spec = cadastrarEAutenticar(ClientFactory.validClientRequest());
        customTime(LocalDateTime.of(2026,12,14,
                                    hora, minuto, segundo), true);

        baseGet(spec, "/emprestimos/horario")
                .statusCode(200)
                .body("permitido", is(permitido))
                .body("abertura", startsWith("08:00"))
                .body("fechamento", startsWith("19:00"))
                .body("mensagem", permitido
                                  ? is(nullValue())
                                  : is("Empréstimo só pode ser solicitado entre 8h e 19h. "
                                       + "Por favor, tente novamente dentro desse horário"));
    }

    @Test(description = "Permite contratar às 8h e às 18h59min59s")
    void deveContratarNosLimitesPermitidos() {
        var cliente = clienteComContaESpec("10000");

        customTime(LocalDateTime.of(2026,12,14,8, 0, 0), true);
        contrataEmprestimo(cliente.spec(),
                           pedidoDeEmprestimo(cliente, 1000f, 12, null))
                .statusCode(201);

        customTime(LocalDateTime.of(2026,12,14,18, 59, 59), true);
        contrataEmprestimo(cliente.spec(),
                           pedidoDeEmprestimo(cliente, 1000f, 12, null))
                .statusCode(201);
    }

    @Test(description = "Falaha ao tentar contratar emprestimo, horario pós 19h")
    void naoDeveContratarEmprestimoForaDoHorario(){
        customTime(LocalDateTime.of(2026,12,14,19, 0,0), true);

        var randomClient = ClientFactory.validCustomRendaClientRequest("15000.00");
        var customSpec = cadastrarEAutenticar(randomClient);
        var accountId = openAccount(customSpec, TipoConta.CORRENTE);
        var emprestimoRequest = new EmprestimoRequest(accountId, 10000f, 12, randomClient.email(),
                              randomClient.senha(), "");

        contrataEmprestimo(customSpec, emprestimoRequest)
            .statusCode(422)
            .body("mensagem", is(
                    "Empréstimo só pode ser solicitado entre 8h e 19h. Por favor, tente novamente dentro desse horário"));

        given()
            .spec(customSpec)
        .when()
            .get("/emprestimos")
        .then()
            .log().ifValidationFails()
            .statusCode(200)
            .body("$", hasSize(0));
    }

    @DataProvider
    public Object[][] limitesDeCreditoValidos() {
        return new Object[][] {
                {1000f, 1, null},
                {100000f, 48, "Compra de imóvel"},
                {20000f, 24, null}
        };
    }

    @Test(dataProvider = "limitesDeCreditoValidos",
            description = "Aceita os limites inclusivos de valor, parcelas e exigência de motivo")
    void deveAceitarLimitesDeCredito(float valor, int parcelas, String motivo) {
        var cliente = clienteComContaESpec("20000");
        customTime(LocalDateTime.of(2026,12,14,12, 0, 0), true);

        simularEmprestimo(cliente, valor, parcelas).statusCode(200).body("aprovado", is(true));

        contrataEmprestimo(cliente.spec(), pedidoDeEmprestimo(cliente, valor, parcelas, motivo))
                .statusCode(201)
                .body("valor", is(valor))
                .body("parcelas", is(parcelas))
                .body("motivo", is(motivo));
    }

    @DataProvider
    public Object[][] limitesDeCreditoInvalidos() {
        return new Object[][] {
                {999.99f, 12, "valor"},
                {100000.01f, 12, "valor"},
                {1000.001f, 12, "valor"},
                {null, 12, "valor"},
                {1000f, 0, "parcelas"},
                {1000f, 49, "parcelas"},
                {1000f, null, "parcelas"}
        };
    }

    @Test(dataProvider = "limitesDeCreditoInvalidos",
            description = "Valida os campos da política de crédito na simulação e na contratação")
    void deveRecusarDadosForaDosLimites(Float valor, Integer parcelas, String campo) {
        var cliente = clienteComContaESpec("20000");
        customTime(LocalDateTime.of(2026,12,14,12, 0, 0), true);

        simularEmprestimo(cliente, valor, parcelas)
                .statusCode(400)
                .body("campos.campo", hasItem(campo));

        var request = new EmprestimoRequest(cliente.contaId(), valor, parcelas,
                                            cliente.cliente().email(), cliente.cliente().senha(), "Compra de imóvel");

        contrataEmprestimo(cliente.spec(), request)
                .statusCode(400)
                .body("campos.campo", hasItem(campo));
    }
    //Este está falhando, parece que não ta somando as parcelas
    @Test(description = "Considera a soma das parcelas de todos os empréstimos ativos")
    void deveSomarParcelasDosEmprestimosAtivos() {
        var cliente = clienteComContaESpec("10000"); //limite 2k
        customTime(LocalDateTime.of(2026,12,14,12, 0, 0), true);

        //primeiro emprestimo de 10.000,00 em 12x a 2,2% ao mês → parcela de R$ 957,25
        pedidoDeEmprestimoComSucesso(cliente, 10000f, 12);
        simularEmprestimo(cliente, 6000f, 12) // simulação de 6k passa
                .statusCode(200)
                .body("aprovado", is(Boolean.TRUE));

        //segundo emprestimo de 10.000,00 em 12x a 2,2% ao mês → parcela de R$ 957,25 + 957,25 = 1914,50
        pedidoDeEmprestimoComSucesso(cliente, 10000f, 12);
        simularEmprestimo(cliente, 6000f, 12) //nova simulação deve falhar
                .statusCode(200)
                .body("aprovado", is(Boolean.FALSE))
                .body("motivoReprovacao", is("A parcela ultrapassa 20% da sua renda mensal"));
    }

    @Test(description = "Falaha ao tentar contratar emprestimo, horario antes das 8h")
    void naoDeveContratarEmprestimoForaDoHorario2(){
        customTime(LocalDateTime.of(2026,12,14,7, 59,59), true);

        var randomClient = ClientFactory.validCustomRendaClientRequest("15000.00");
        var customSpec = cadastrarEAutenticar(randomClient);
        var accountId = openAccount(customSpec, TipoConta.CORRENTE);
        var emprestimoRequest = new EmprestimoRequest(accountId, 10000f, 12, randomClient.email(),
                                                                       randomClient.senha(), "");
        contrataEmprestimo(customSpec, emprestimoRequest)
            .statusCode(422)
            .body("mensagem", is(
            "Empréstimo só pode ser solicitado entre 8h e 19h. Por favor, tente novamente dentro desse horário"));

        //garante que não há emprestimos ativos
        given()
            .spec(customSpec)
        .when()
            .get("/emprestimos")
        .then()
            .log().all()
            .statusCode(200)
            .body("$", hasSize(0));
    }

    //esse ta falhando
    @Test(description = "Deve falhar ao contratar o 2º emprestimo que ultrapassa o limite de comprometimento de 20%")
    void naoDeveContratrarEmprestimoUltrapassandoLimiteDaParcela() throws Exception {
        customTime(LocalDateTime.of(2026,12,14,12, 0, 0), true);

        var randomClient = ClientFactory.validCustomRendaClientRequest("10000.00");
        var customSpec = cadastrarEAutenticar(randomClient);
        var accountId = openAccount(customSpec, TipoConta.CORRENTE);

        var requestBody = new EmprestimoRequest(
                accountId, 19000f, 12, randomClient.email(), randomClient.senha(), ""
        );

        //1° emprestimo OK
        contrataEmprestimo(customSpec, requestBody)
                    .statusCode(201)
                    .body("parcelas", is(requestBody.parcelas()))
                    .body("id", is(notNullValue()))
                    .body("status", is("ATIVO"))
                    .body("parcelasPagas", is(0));

        //valida que ja existe um emprestimo ativo
        given()
                .spec(customSpec)
                .when()
                .get("/emprestimos")
                .then()
                .log().all()
                .statusCode(200)
                .body("$", hasSize(1));

        //aqui deve falhar, pois o primeiro já comprometeu boa parte do limite de parcela
        contrataEmprestimo(customSpec, requestBody)
                .statusCode(422);

    }

    //esse ta falhando
    @Test(description = "Nao contrata emprestimo acima de 22k sem passar motivo")
    void naoDeveContratarEmprestimoAcimaDe20kSemMotivo(){
        customTime(LocalDateTime.of(2026,12,14,12, 0,0), true);

        var randomClient = ClientFactory.validCustomRendaClientRequest("15000.00");
        var customSpec = cadastrarEAutenticar(randomClient);
        var accountId = openAccount(customSpec, TipoConta.CORRENTE);
        var emprestimoRequest = new EmprestimoRequest(accountId, 21000f, 24, randomClient.email(),
                                                      randomClient.senha(), null);

        contrataEmprestimo(customSpec, emprestimoRequest)
                .statusCode(422)
                .body("motivo", is(notNullValue()));

    }

    @Test(description = "Contrata emprestimo com sucesso, renda acima de 15k")
    void deveContratarEmprestimoComSucessoRendaAcimaDe15k() {
        customTime(LocalDateTime.of(2026,12,14,12, 0, 0), true);

        var randomClient = ClientFactory.validCustomRendaClientRequest("16000.00");
        var customSpec = cadastrarEAutenticar(randomClient);
        var accountId = openAccount(customSpec, TipoConta.CORRENTE);
        var emprestimoRequest = new EmprestimoRequest(accountId, 15000f, 12, randomClient.email(),
                                                      randomClient.senha(), "");

        contrataEmprestimo(customSpec, emprestimoRequest)
                .statusCode(201)
                .body("id", is(notNullValue()))
                .body("status", is("ATIVO"))
                .body("parcelasPagas", is(0));
    }

    @Test(description = "Deve falhar ao contratar o 2º emprestimo que ultrapassa o limite de comprometimento de 50%")
    void naoDeveContratrarEmprestimoUltrapassandoLimiteDaParcelaRendaAcimaDe15k() throws Exception {
        customTime(LocalDateTime.of(2026,12,14,12, 0, 0), true);

        var randomClient = ClientFactory.validCustomRendaClientRequest("16000.00");
        var customSpec = cadastrarEAutenticar(randomClient);
        var accountId = openAccount(customSpec, TipoConta.CORRENTE);

        var requestBody = new EmprestimoRequest(
                accountId, 50000f, 12, randomClient.email(), randomClient.senha(), "Compra de Veiculo"
        );
        // 1° emprestimo OK
        contrataEmprestimo(customSpec, requestBody)
                .statusCode(201)
                .body("parcelas", is(requestBody.parcelas()))
                .body("id", is(notNullValue()))
                .body("status", is("ATIVO"))
                .body("parcelasPagas", is(0));

        // valida que ja existe um emprestimo ativo
        given()
                .spec(customSpec)
                .when()
                .get("/emprestimos")
                .then()
                .log().all()
                .statusCode(200)
                .body("$", hasSize(1));

        // aqui deve falhar, pois o primeiro já comprometeu boa parte do limite de parcela
        contrataEmprestimo(customSpec, requestBody)
                .statusCode(422)
                .body("motivo", is(notNullValue()));

    }

    @Test(description = "Contrata emprestimo acima de 20k com sucesso ao passar o motivo, renda acima de 15k")
    void deveContratarEmprestimoComSucessoAcimaDe20kRendaAcimaDe15k() {
        customTime(LocalDateTime.of(2026,12,14,12, 0, 0), true);

        var randomClient = ClientFactory.validCustomRendaClientRequest("16000.00");
        var customSpec = cadastrarEAutenticar(randomClient);
        var accountId = openAccount(customSpec, TipoConta.CORRENTE);
        var emprestimoRequest = new EmprestimoRequest(accountId, 60000f, 24, randomClient.email(),
                                                      randomClient.senha(), "Compra de Moto");

        contrataEmprestimo(customSpec, emprestimoRequest)
                .statusCode(201)
                .body("id", is(notNullValue()))
                .body("status", is("ATIVO"))
                .body("parcelasPagas", is(0))
                .body("motivo", is(emprestimoRequest.motivo()));
    }

    @DataProvider
    public Object[][] credenciaisDeConfirmacaoInvalidas() {
        return new Object[][] {
                {"outro@example.com", "senha123"},
                {null, "senha-incorreta"},
                {null, null}
        };
    }
    //está falhando em relação a senha, mesmo se for inválida ou até null a operação é concluida com sucesso 201
    @Test(dataProvider = "credenciaisDeConfirmacaoInvalidas",
            description = "Recusa a contratação quando e-mail ou senha de confirmação são inválidos")
    void deveRecusarCredenciaisDeConfirmacao(String email, String senha) {
        var cliente = clienteComContaESpec("10000");
        customTime(LocalDateTime.of(2026,12,14,12, 0, 0), true);

        var request = new EmprestimoRequest(cliente.contaId(), 10000f, 12,
                                            email == null ? cliente.cliente().email() : email, senha, null);

        contrataEmprestimo(cliente.spec(), request)
                .statusCode(422)
                .log().all()
                .body("mensagem", is("E-mail ou senha não conferem com o cadastro"));

        baseGet(cliente.spec(), "/emprestimos")
                .statusCode(200)
                .body("$", hasSize(0));
        validarSaldo(cliente, cliente.contaId(), 0f);
    }

    @Test(description = "Credita a conta escolhida e gera todas as parcelas mensais")
    void deveCreditarContaEscolhidaEGerarCronograma() {
        var cliente = clienteComContaESpec("10000");
        var poupancaId = openAccount(cliente.spec, TipoConta.POUPANCA);;
        customTime(LocalDateTime.of(2026,12,14,12,0,15), true);

        var request = new EmprestimoRequest(poupancaId, 10000f, 12,
                                            cliente.cliente().email(), cliente.cliente().senha(), null);

        var id = contrataEmprestimo(cliente.spec(), request)
                .statusCode(201)
                .body("contaId", is(poupancaId))
                .body("status", is("ATIVO"))
                .body("parcelasPagas", is(0))
                .body("contratadoEm", is("2026-12-14T12:00:15"))
                .extract().jsonPath().getInt("id");

        validarSaldo(cliente, poupancaId, 10000f);
        validarSaldo(cliente, cliente.contaId(), 0f);

        var parcelas = baseGet(cliente.spec(), "/emprestimos/" + id + "/parcelas")
                .statusCode(200)
                .body("$", hasSize(12));

        var dataContratacao = LocalDate.of(2026, 12, 14);
        for (int numero = 1; numero <= 12; numero++) {
            var item = "[" + (numero - 1) + "]";
            parcelas.body(item + ".numero", is(numero))
                    .body(item + ".vencimento", is(dataContratacao.plusMonths(numero).toString()))
                    .body(item + ".valor", is(957.25f))
                    .body(item + ".paga", is(false));
        }
    }

    @Test(description = "Lista somente os empréstimos próprios em ordem da contratação mais recente")
    void deveListarEmprestimosPropriosEmOrdem() {
        var cliente = clienteComContaESpec("10000");
        var outro = clienteComContaESpec("10000");

        customTime(LocalDateTime.of(2026,12,14,12, 0, 0), true);
        var primeiro = pedidoDeEmprestimoComSucesso(cliente, 1000f, 12);
        customTime(LocalDateTime.of(2026,12,14,13, 0, 0), true);
        var segundo = pedidoDeEmprestimoComSucesso(cliente, 2000f, 12);
        var emprestimoDeOutroCliente = pedidoDeEmprestimoComSucesso(outro, 3000f, 12);

        customTime(LocalDateTime.of(2026,12,14,20, 0, 0), true);
        baseGet(cliente.spec(), "/emprestimos")
                .statusCode(200)
                .body("id", contains(segundo, primeiro))
                .body("[0].valor", is(2000f))
                .body("[0].parcelas", is(12))
                .body("[0].status", is("ATIVO"))
                .body("[0].parcelasPagas", is(0));

        baseGet(cliente.spec(), "/emprestimos/" + segundo)
                .statusCode(200)
                .body("id", is(segundo))
                .body("contaId", is(cliente.contaId()))
                .body("valor", is(2000f))
                .body("parcelas", is(12));

        var caminhoDeOutro = "/emprestimos/" + emprestimoDeOutroCliente;
        baseGet(cliente.spec(), caminhoDeOutro)
                .statusCode(403);
        baseGet(cliente.spec(), caminhoDeOutro + "/parcelas")
                .statusCode(403);
        pagarEmprestimo(cliente, emprestimoDeOutroCliente, 1, cliente.contaId())
                .statusCode(403);
    }

    @DataProvider
    public Object[][] datasDePagamentoNormal() {
        return new Object[][] {
                {LocalDateTime.parse("2027-01-13T20:00:15")}, // Falta menos de um mês
                {LocalDateTime.parse("2027-01-14T20:00:15")}, // No vencimento
                {LocalDateTime.parse("2027-01-15T20:00:15")}  // Em atraso
        };
    }
    //Está falahando, cobrando o valor errado da parcela. na simulação é X e na cobrança é Y (valor a mais ainda stonks)
    @Test(dataProvider = "datasDePagamentoNormal",
            description = "Debita o valor contratado da conta escolhida e registra o pagamento normal")
    void devePagarParcelaPeloValorContratado(LocalDateTime dataPagamento) {
        var cliente = clienteComContaESpec("10000");
        customTime(LocalDateTime.of(2026,12,14,12, 0, 0), true);
        var id = pedidoDeEmprestimoComSucesso(cliente, 10000f, 12);
        var contaDebitoId = openAccount(cliente.spec, TipoConta.POUPANCA);

        given()
            .spec(cliente.spec())
            .body(Map.of("valor", 2000))
        .when()
            .post("/contas/{id}/deposito", contaDebitoId)
        .then()
            .log().ifValidationFails()
            .statusCode(200);

        customTime(dataPagamento, true);
        var parcelaEmAberto = baseGet(cliente.spec(), "/emprestimos/" + id + "/parcelas")
                .statusCode(200)
                .extract().response();

        pagarEmprestimo(cliente, id, 1, contaDebitoId)
                .statusCode(200)
                .body("paga", is(true))
                .body("antecipada", is(false))
                .body("pagaEm", is(dataPagamento.toString()))
                .body("valorPago", is(957.25f));

        parcelaEmAberto
                .then()
                   .body("[0].tipoPagamento", is("PAGAMENTO"))
                   .body("[0].mesesParaVencimento", is(0))
                   .body("[0].valorParaPagamento", is(957.25f));

        validarSaldo(cliente, contaDebitoId, 1042.75f);
        validarSaldo(cliente, cliente.contaId(), 10000f);
    }

    @Test(description = "Recusa pagamento sem saldo e mantém a parcela em aberto")
    void deveRecusarPagamentoSemSaldo() {
        var cliente = clienteComContaESpec("10000");
        customTime(LocalDateTime.of(2026,12,14, 12, 0, 0), true);
        var id = pedidoDeEmprestimoComSucesso(cliente, 10000f, 12);
        var contaSemSaldo = openAccount(cliente.spec, TipoConta.POUPANCA);

        pagarEmprestimo(cliente, id, 1, contaSemSaldo)
                .statusCode(422)
                .body("mensagem", is("Saldo insuficiente para pagar a parcela"));

        validarSaldo(cliente, contaSemSaldo, 0f);
        baseGet(cliente.spec(), "/emprestimos/" + id + "/parcelas?pagas=true")
                .statusCode(200)
                .body("$", hasSize(0));
    }

    @Test(description = "Quita na última parcela e impede um segundo débito")
    void deveQuitarEmprestimoEImpedirPagamentoDuplicado() {
        var cliente = clienteComContaESpec("6000");
        customTime(LocalDateTime.of(2026,12,14, 12, 0, 0), true);
        var id = pedidoDeEmprestimoComSucesso(cliente, 1000f, 1);

        pagarEmprestimo(cliente, id, 1, cliente.contaId())
                .statusCode(200)
                .body("paga", is(true))
                .body("valorPago", is(1000f));

        baseGet(cliente.spec(), "/emprestimos/" + id)
                .statusCode(200)
                .body("status", is("QUITADO"))
                .body("parcelasPagas", is(1));

        pagarEmprestimo(cliente, id, 1, cliente.contaId())
                .statusCode(422)
                .body("mensagem", is("Esta parcela já foi paga"));

        validarSaldo(cliente, cliente.contaId(), 0f);
    }

    @Test(description = "Antecipa parcela em três meses com desconto e registra a antecipação na consulta")
    void deveAnteciparParcelaComTresMesesDeDesconto() {
        var cliente = clienteComContaESpec("10000");
        var dataPagamento = LocalDateTime.of(2026, 12, 14, 12, 0, 10);
        customTime(dataPagamento, true);

        var id = pedidoDeEmprestimoComSucesso(cliente, 10000f, 12);

        validarSaldo(cliente, cliente.contaId(), 10000f);

        baseGet(cliente.spec(), "/emprestimos/" + id + "/parcelas")
                .statusCode(200)
                .rootPath("find { it.numero == 3 }")
                    .body("vencimento", is("2027-03-14"))
                    .body("valor", is(957.25f))
                    .body("paga", is(false))
                    .body("mesesParaVencimento", is(3))
                    .body("tipoPagamento", is("ANTECIPACAO"))
                    .body("valorParaPagamento", is(896.75f));

        pagarEmprestimo(cliente, id, 3, cliente.contaId())
                .statusCode(200)
                .body("numero", is(3))
                .body("paga", is(true))
                .body("antecipada", is(true))
                .body("valorPago", is(896.75f));

        validarSaldo(cliente, cliente.contaId(), 9103.25f);

        baseGet(cliente.spec(), "/emprestimos/" + id + "/parcelas?pagas=true")
                .statusCode(200)
                .body("$", hasSize(1))
                .body("[0].numero", is(3))
                .body("[0].paga", is(true))
                .body("[0].antecipada", is(true))
                .body("[0].valorPago", is(896.75f))
                .body("[0].pagaEm", is(dataPagamento.toString()));
    }

    @Test(description = "Antecipa parcela em três meses com desconto e registra a antecipação na consulta")
    void deveFalharAoPagarEmprestimoComContaImpropia() {
        var dataPagamento = LocalDateTime.of(2026, 12, 14, 12, 0, 10);
        customTime(dataPagamento, true);

        //cliente que vai fornecer o contaId errado para tentar debitar o pagamento do emprestimo
        var outroCliente = clienteComContaESpec("10000");

        var clienteCorreto = clienteComContaESpec("10000");
        var idEmprestimo = pedidoDeEmprestimoComSucesso(clienteCorreto, 10000f, 12);

        baseGet(clienteCorreto.spec(), "/emprestimos/" + idEmprestimo + "/parcelas")
                .statusCode(200)
                .rootPath("find { it.numero == 3 }")
                    .body("vencimento", is("2027-03-14"))
                    .body("valor", is(957.25f))
                    .body("paga", is(false))
                    .body("mesesParaVencimento", is(3))
                    .body("tipoPagamento", is("ANTECIPACAO"))
                    .body("valorParaPagamento", is(896.75f));

        pagarEmprestimo(clienteCorreto, idEmprestimo, 3, outroCliente.contaId) //passando conta errada
                .body("mensagem", is("Esta conta pertence a outro cliente"));

        validarSaldo(clienteCorreto, clienteCorreto.contaId(), 10000.0F);

        baseGet(clienteCorreto.spec(), "/emprestimos/" + idEmprestimo + "/parcelas?pagas=true")
                .statusCode(200)
                .body("$", hasSize(0));
    }

//    =====================================================================

    private static ValidatableResponse contrataEmprestimo(RequestSpecification customSpec, EmprestimoRequest emprestimoRequest) {
        return given()
                .spec(customSpec)
                .body(emprestimoRequest)
                .log().body()
            .when()
                .post("/emprestimos")
            .then()
                .log().ifValidationFails();
    }


    private record ClienteComConta(ClientRequest cliente, RequestSpecification spec, int contaId) {}

    private ClienteComConta clienteComContaESpec(String renda) {
        var cliente = ClientFactory.validCustomRendaClientRequest(renda);
        var spec = cadastrarEAutenticar(cliente);
        return new ClienteComConta(cliente, spec, openAccount(spec, TipoConta.CORRENTE));
    }

    private ValidatableResponse simularEmprestimo(ClienteComConta cliente, Float valor, Integer parcelas) {
        return given()
                    .spec(cliente.spec())
                    .body(new SimulacaoEmprestimoRequest(valor, parcelas))
              .when()
                    .post("/emprestimos/simulacoes")
              .then()
                    .log().ifValidationFails();
    }

    private void validarSaldo(ClienteComConta cliente, int contaId, float saldo) {
        baseGet(cliente.spec(), "/contas")
                .statusCode(200)
                .body("find { it.id == " + contaId + " }.saldo", is(saldo));
    }

    private int pedidoDeEmprestimoComSucesso(ClienteComConta cliente, float valor, int parcelas) {
        return contrataEmprestimo(cliente.spec(), pedidoDeEmprestimo(cliente, valor, parcelas, null))
                .log().ifValidationFails()
                .statusCode(201)
                .body("id", is(notNullValue()))
                .extract().path("id");
    }

    private EmprestimoRequest pedidoDeEmprestimo(ClienteComConta cliente, float valor, int parcelas, String motivo) {
        return new EmprestimoRequest(cliente.contaId(), valor, parcelas,
                                     cliente.cliente().email(), cliente.cliente().senha(), motivo);
    }

    private ValidatableResponse pagarEmprestimo(ClienteComConta cliente, int id, int numero, Integer contaId) {
        return given()
                .spec(cliente.spec())
                .body(Map.of("contaId", contaId))
            .when()
                .post("/emprestimos/{id}/parcelas/{numero}/pagamento", id, numero)
            .then()
                .log().ifValidationFails();
    }

    private ValidatableResponse baseGet(RequestSpecification spec, String caminho) {
        return given()
                .spec(spec)
              .when()
                .get(caminho)
              .then()
                .log().ifValidationFails();
    }

}
