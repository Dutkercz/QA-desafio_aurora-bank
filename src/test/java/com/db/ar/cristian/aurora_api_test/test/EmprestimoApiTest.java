package com.db.ar.cristian.aurora_api_test.test;

import com.db.ar.cristian.aurora_api_test.config.BaseApiTestSetup;
import com.db.ar.cristian.aurora_api_test.factory.ClientFactory;
import com.db.ar.cristian.aurora_api_test.model.LoginRequest;
import com.db.ar.cristian.aurora_api_test.model.SimulacaoEmprestimoRequest;
import org.testng.annotations.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

public class EmprestimoApiTest extends BaseApiTestSetup {

    @Test(description = "Retorna a lista de emprestimos do cliente autenticado")
    void deveRetornarEmprestimoComSucesso() {
        given()
                .spec(authSpec)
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
        var valor = 15000f;
        var parcelas = 36;
        var simulacaoRequest = new SimulacaoEmprestimoRequest(valor, parcelas);

        given()
            .spec(authSpec)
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
        var valor = 30000f;
        var parcelas = 36;
        var simulacaoRequest = new SimulacaoEmprestimoRequest(valor, parcelas);

        given()
            .spec(authSpec)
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
        var randomClient = ClientFactory.validCustomRendaClientRequest("15000");
        registerClient(randomClient);
        var login = new LoginRequest(randomClient.cpf(), randomClient.senha());
        var token = getLoginToken(login);

        var valor = 31339.80f; //valor maximo permitido em 12x para uma renda de 15k exatos e 20% de comprometimento
        var parcelas = 12;
        var simulacaoRequest = new SimulacaoEmprestimoRequest(valor, parcelas);

        given()
                .spec(customAuthSpec(token))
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


    @Test(description = "Erro ao simular com comprometimento acima de 20% para renda de 15k exatos")
    void naoDeveRealizarUmaSimulacaoAprovadaNoLimiteDaRenda() {
        var randomClient = ClientFactory.validCustomRendaClientRequest("15000");
        registerClient(randomClient);
        var login = new LoginRequest(randomClient.cpf(), randomClient.senha());
        var token = getLoginToken(login);

        var valor = 31339.90f; //valor alguns centavos acima do permitido em 12x para uma renda de 15k exatos
        var parcelas = 12;
        var simulacaoRequest = new SimulacaoEmprestimoRequest(valor, parcelas);

        given()
            .spec(customAuthSpec(token))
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

    @Test(description = "Testa o limite de emprestimos de 100k")
    void naoDeveAutorizarSimulacaoAlemDoLimiteDeEmprestimos() {
        var randomClient = ClientFactory.validCustomRendaClientRequest("20000");
        registerClient(randomClient);
        var login = new LoginRequest(randomClient.cpf(), randomClient.senha());
        var token = getLoginToken(login);

        var valor = 100000.05f;
        var parcelas = 12;
        var simulacaoRequest = new SimulacaoEmprestimoRequest(valor, parcelas);
        given()
            .spec(customAuthSpec(token))
            .body(simulacaoRequest)
            .log().body()
            .when()
            .post("/emprestimos/simulacoes")
        .then()
            .log().ifValidationFails()
            .statusCode(400)
            .body("campos[0].campo", equalTo("valor"))
            .body("campos[0].mensagem", equalTo("O valor máximo do empréstimo é R$ 100.000,00"));
    }


    @Test(description = "Testa o limite de comprometimento de renda de 50% pra rendas acima de 15k")
    void deveRealizarUmaSimulacaoComSucessoRendaAlta() {
        var randomClient = ClientFactory.validCustomRendaClientRequest("15000.02");
        registerClient(randomClient);
        var login = new LoginRequest(randomClient.cpf(), randomClient.senha());
        var token = getLoginToken(login);

        var valor = 78349.65f; // em 12x é o valor máximo que passaria
        var parcelas = 12;
        var simulacaoRequest = new SimulacaoEmprestimoRequest(valor, parcelas);
        given()
                .spec(customAuthSpec(token))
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
        var randomClient = ClientFactory.validCustomRendaClientRequest("15000.02");
        registerClient(randomClient);
        var login = new LoginRequest(randomClient.cpf(), randomClient.senha());
        var token = getLoginToken(login);

        var valor = 78349.70f; // em 12x esse valor não deve passar, por algumas moedas...
        var parcelas = 12;
        var simulacaoRequest = new SimulacaoEmprestimoRequest(valor, parcelas);
        given()
                .spec(customAuthSpec(token))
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
//
//    @Test(description = "Contrata emprestimo com sucesso, renda de até 15k")
//    void deveContratarEmprestimoComSucesso(){
//        customTime(12, 0,0, true);
//
//        var randomClient = ClientFactory.validCustomRendaClientRequest("15000.00");
//        registerClient(randomClient);
//        var login = new LoginRequest(randomClient.cpf(), randomClient.senha());
//        var token = getLoginToken(login);
//
//        given()
//                .spec(authSpec)
//                .body()
//
//        resetTime();
//    }


}
