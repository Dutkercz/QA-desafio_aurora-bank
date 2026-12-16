package com.db.ar.cristian.aurora_api_test.test;

import com.db.ar.cristian.aurora_api_test.config.BaseApiTestSetup;
import com.db.ar.cristian.aurora_api_test.factory.ClientFactory;
import com.db.ar.cristian.aurora_api_test.model.EmprestimoRequest;
import org.testng.annotations.Test;

import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

public class EmprestimoJsonSchemaTest extends BaseApiTestSetup {

    @Test
    public void emprestimoJsonSchemaTest(){
        var cliente = ClientFactory.validClientRequest();
        var spec = cadastrarEAutenticar(cliente);
        var accountId = openAccount(spec, TipoConta.CORRENTE);
        var emprestimoRequest = new EmprestimoRequest(accountId, 15000.0f,
                                    36, cliente.email(), cliente.senha(), "");

        given()
                .spec(spec)
                .body(emprestimoRequest)
        .when()
                .post("/emprestimos")
        .then()
                .log().ifValidationFails()
                .statusCode(201)
                .body(matchesJsonSchemaInClasspath("schemas/emprestimo-schema.json"));

    }

}
