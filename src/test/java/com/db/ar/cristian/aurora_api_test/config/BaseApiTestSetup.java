package com.db.ar.cristian.aurora_api_test.config;

import com.db.ar.cristian.aurora_api_test.factory.ClientFactory;
import com.db.ar.cristian.aurora_api_test.model.AccountRequest;
import com.db.ar.cristian.aurora_api_test.model.ClientRequest;
import com.db.ar.cristian.aurora_api_test.model.CustomTimeRequest;
import com.db.ar.cristian.aurora_api_test.model.LoginRequest;
import io.restassured.RestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import org.testng.annotations.AfterSuite;
import org.testng.annotations.BeforeSuite;

import java.time.LocalDateTime;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;

public abstract class BaseApiTestSetup {

    protected static RequestSpecification publicSpec;
    protected static RequestSpecification authSpec;
    protected static ClientRequest clienteRendaNormal;

    @BeforeSuite
    public void setup() {
        DatabaseCleanup.cleanTables("clientes", "contas", "emprestimos");
        assertEquals(0, DatabaseCleanup.verifyTables("clientes"));

        RestAssured.baseURI = "http://localhost:8080/api";

        publicSpec = new RequestSpecBuilder()
                .setContentType(ContentType.JSON)
                .setAccept(ContentType.JSON).build();

        clienteRendaNormal = ClientFactory.validClientRequest();
        var clientLogin = new LoginRequest(clienteRendaNormal.cpf(), clienteRendaNormal.senha());

        registerClient(clienteRendaNormal);
        var token = getLoginToken(clientLogin);

        authSpec = customAuthSpec(token);
    }

    @AfterSuite
    public void tearDown() {
        DatabaseCleanup.cleanTables("clientes", "contas", "emprestimos");
        assertEquals(0, DatabaseCleanup.verifyTables("clientes"));
    }

    protected static RequestSpecification customAuthSpec(String token) {
        return new RequestSpecBuilder().addRequestSpecification(publicSpec)
                                       .addHeader("Authorization", "Bearer " + token).build();
    }

    public static void resetTime(){
        given()
            .spec(publicSpec)
        .when()
            .delete("/suporte/relogio")
        .then()
            .statusCode(200);
    }

    public static void customTime(LocalDateTime dateTime, Boolean fixo) {
        given()
            .spec(publicSpec)
            .body(new CustomTimeRequest(dateTime, fixo))
        .when()
            .put("/suporte/relogio")
        .then()
            .log().ifValidationFails()
            .statusCode(200);
    }


    protected static String getLoginToken(LoginRequest login) {
        return given()
                .spec(publicSpec)
                .body(login)
            .when()
                .post("/auth/login")
            .then()
                .log().all()
                .statusCode(200).body("token", is(notNullValue()))
                .extract().path("token");
    }

    protected static Integer registerClient(ClientRequest client) {
        return given(publicSpec)
            .body(client)
        .when()
            .post("/clientes")
        .then()
            .log().all()
            .statusCode(201)
            .body("id", is(notNullValue()))
            .extract().path("id");
    }

    public enum TipoConta{
        CORRENTE, POUPANCA
    }
    protected Integer openAccount(RequestSpecification spec, TipoConta tipo) {
        return given()
                .spec(spec)
                .body(new AccountRequest(tipo.toString()))
            .when()
                .post("/contas")
            .then()
                .log().ifValidationFails()
                .statusCode(201)
                .body("id", is(notNullValue()))
                .extract().path("id");
    }

}
