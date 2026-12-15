package com.db.ar.cristian.aurora_api_test.config;

import org.springframework.beans.factory.annotation.Value;

import java.sql.*;

public class DatabaseCleanup {


    private static final String URL = "jdbc:postgresql://localhost:5432/aurorabank";
    private static final String USERNAME = "aurora";
    private static final String PASSWORD = "aurora123";

    public static void cleanTables(String... tables) {
        String tablesList = String.join(", ", tables);
        String sql = "TRUNCATE TABLE " + tablesList + " CASCADE";

        try(Connection conn = DriverManager.getConnection(URL, USERNAME, PASSWORD);) {
            Statement stmt = conn.createStatement();
            stmt.execute(sql);

        } catch (SQLException e) {
            throw new RuntimeException("Erro na limpeza das tabelas "  + tablesList, e);
        }
    }

    public static Long verifyTables(String table) {
        String sql = "SELECT COUNT(*) FROM " + table;

        try (Connection conn = DriverManager.getConnection(URL, USERNAME, PASSWORD);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            if (rs.next()) {
                return rs.getLong(1);
            }
            return 0L;

        } catch (Exception e) {
            throw new RuntimeException("Erro ao contar linhas da tabela: " + table, e);
        }
    }
}