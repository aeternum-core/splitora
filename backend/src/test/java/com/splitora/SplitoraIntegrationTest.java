package com.splitora;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SplitoraIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private Flyway flyway;

    @BeforeEach
    void resetDatabase() {
        flyway.clean();
        flyway.migrate();
    }

    @Test
    void fullEndToEndThreeUserWalletGroupExpenseAndSettlementFlow() throws Exception {
        // 1. Unauthorized check
        mockMvc.perform(get("/api/wallet"))
                .andExpect(status().isUnauthorized());

        // 2. Register User A, User B, User C
        JsonNode userA = registerUser("Aarav Sharma", "aarav", "aarav@splitora.test", "Pass@1234");
        JsonNode userB = registerUser("Bhavna Patel", "bhavna", "bhavna@splitora.test", "Pass@1234");
        JsonNode userC = registerUser("Chirag Nair", "chirag", "chirag@splitora.test", "Pass@1234");

        String tokenA = userA.get("token").asText();
        String tokenB = userB.get("token").asText();
        String tokenC = userC.get("token").asText();

        long idA = userA.get("user").get("id").asLong();
        long idB = userB.get("user").get("id").asLong();
        long idC = userC.get("user").get("id").asLong();

        // Duplicate registration rejected
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Dup","username":"aarav","email":"other@splitora.test","password":"Password123"}
                                """))
                .andExpect(status().isConflict());

        // Wrong password login rejected
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"identifier":"aarav","password":"WrongPassword"}
                                """))
                .andExpect(status().isUnauthorized());

        // 3. Add simulated funds to wallets (with idempotency test)
        mockMvc.perform(post("/api/wallet/add-funds")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount": 2000.00, "note": "Initial top-up", "idempotencyKey": "fund-a-1"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(2000.00));

        // Duplicate idempotencyKey should not double-credit
        mockMvc.perform(post("/api/wallet/add-funds")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount": 2000.00, "note": "Initial top-up", "idempotencyKey": "fund-a-1"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(2000.00));

        mockMvc.perform(post("/api/wallet/add-funds")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount": 1500.00, "note": "Top-up B"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(1500.00));

        mockMvc.perform(post("/api/wallet/add-funds")
                        .header("Authorization", "Bearer " + tokenC)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount": 1000.00, "note": "Top-up C"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(1000.00));

        // Negative amount rejected
        mockMvc.perform(post("/api/wallet/add-funds")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount": -50.00}
                                """))
                .andExpect(status().isBadRequest());

        // 4. Peer transfer A -> B (₹300) + insufficient balance + self-transfer validation
        mockMvc.perform(post("/api/wallet/transfer")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recipientIdentifier":"bhavna","amount":300.00,"note":"Movie ticket advance"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.displayCategory").value("MONEY_SENT"))
                .andExpect(jsonPath("$.balanceAfterForCurrentUser").value(1700.00));

        // Insufficient balance rejected
        mockMvc.perform(post("/api/wallet/transfer")
                        .header("Authorization", "Bearer " + tokenC)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recipientIdentifier":"aarav","amount":5000.00}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INSUFFICIENT_BALANCE"));

        // Self transfer rejected
        mockMvc.perform(post("/api/wallet/transfer")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recipientIdentifier":"aarav","amount":10.00}
                                """))
                .andExpect(status().isBadRequest());

        // 5. Create group and add User B and User C
        MvcResult groupRes = mockMvc.perform(post("/api/groups")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Goa Weekend Trip","description":"Shared trip expenses","memberIdentifiers":["bhavna","chirag"]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.members.length()").value(3))
                .andReturn();
        long groupId = objectMapper.readTree(groupRes.getResponse().getContentAsString()).get("id").asLong();

        // 6. Create shared expenses using EQUAL, EXACT, and PERCENTAGE splits
        // Expense 1: A pays ₹900 EQUAL across A, B, C -> each owes ₹300 -> A:+600, B:-300, C:-300
        mockMvc.perform(post("/api/expenses")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "groupId": %d,
                                  "paidByUserId": %d,
                                  "description": "Villa Booking",
                                  "category": "TRAVEL",
                                  "totalAmount": 900.00,
                                  "splitMethod": "EQUAL",
                                  "participants": [{"userId": %d}, {"userId": %d}, {"userId": %d}]
                                }
                                """.formatted(groupId, idA, idA, idB, idC)))
                .andExpect(status().isCreated());

        // Expense 2: B pays ₹300 EXACT: A=100, C=200 -> A:+500, B:0, C:-500
        mockMvc.perform(post("/api/expenses")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "groupId": %d,
                                  "paidByUserId": %d,
                                  "description": "Seafood Dinner",
                                  "category": "FOOD",
                                  "totalAmount": 300.00,
                                  "splitMethod": "EXACT",
                                  "participants": [
                                    {"userId": %d, "exactAmount": 100.00},
                                    {"userId": %d, "exactAmount": 200.00}
                                  ]
                                }
                                """.formatted(groupId, idB, idA, idC)))
                .andExpect(status().isCreated());

        // Expense 3: C pays ₹200 PERCENTAGE: A=50% (100), B=50% (100) -> A:+400, B:-100, C:-300
        mockMvc.perform(post("/api/expenses")
                        .header("Authorization", "Bearer " + tokenC)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "groupId": %d,
                                  "paidByUserId": %d,
                                  "description": "Scooter Rentals",
                                  "category": "TRAVEL",
                                  "totalAmount": 200.00,
                                  "splitMethod": "PERCENTAGE",
                                  "participants": [
                                    {"userId": %d, "percentage": 50},
                                    {"userId": %d, "percentage": 50}
                                  ]
                                }
                                """.formatted(groupId, idC, idA, idB)))
                .andExpect(status().isCreated());

        // 7. Verify debt calculation & simplification: A=+400, B=-100, C=-300 => C->A:300, B->A:100
        MvcResult debtRes = mockMvc.perform(get("/api/groups/" + groupId + "/debts")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balanceChecksum").value(0.00))
                .andExpect(jsonPath("$.suggestedTransferCount").value(2))
                .andReturn();

        JsonNode debtJson = objectMapper.readTree(debtRes.getResponse().getContentAsString());
        assertThat(debtJson.get("totalOwed").decimalValue()).isEqualByComparingTo("400.00");
        assertThat(debtJson.get("totalReceivable").decimalValue()).isEqualByComparingTo("400.00");

        // 8. Over-settlement rejected
        mockMvc.perform(post("/api/settlements")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"groupId":%d,"payerUserId":%d,"receiverUserId":%d,"amount":250.00,"paymentMethod":"WALLET"}
                                """.formatted(groupId, idB, idA)))
                .andExpect(status().isBadRequest());

        // 9. Complete settlements via wallet: B->A ₹100, C->A ₹300
        mockMvc.perform(post("/api/settlements")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"groupId":%d,"payerUserId":%d,"receiverUserId":%d,"amount":100.00,"paymentMethod":"WALLET","note":"Settling Goa split"}
                                """.formatted(groupId, idB, idA)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        mockMvc.perform(post("/api/settlements")
                        .header("Authorization", "Bearer " + tokenC)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"groupId":%d,"payerUserId":%d,"receiverUserId":%d,"amount":300.00,"paymentMethod":"WALLET","note":"Settling Goa split"}
                                """.formatted(groupId, idC, idA)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // 10. Verify group is now completely settled
        mockMvc.perform(get("/api/groups/" + groupId + "/debts")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allSettled").value(true))
                .andExpect(jsonPath("$.suggestedTransferCount").value(0));

        // 11. Verify final wallet balances:
        // A: 2000 - 300 (transfer to B) + 100 (from B) + 300 (from C) = 2100.00
        // B: 1500 + 300 (from A) - 100 (to A) = 1700.00
        // C: 1000 - 300 (to A) = 700.00
        mockMvc.perform(get("/api/wallet").header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(2100.00));
        mockMvc.perform(get("/api/wallet").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(1700.00));
        mockMvc.perform(get("/api/wallet").header("Authorization", "Bearer " + tokenC))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(700.00));

        // 12. Verify transaction history & dashboard summary
        mockMvc.perform(get("/api/transactions?category=SETTLEMENT_PAYMENT")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));

        mockMvc.perform(get("/api/dashboard/summary")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.walletBalance").value(2100.00))
                .andExpect(jsonPath("$.activeGroupsCount").value(1));
    }

    private JsonNode registerUser(String fullName, String username, String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"%s","username":"%s","email":"%s","password":"%s"}
                                """.formatted(fullName, username, email, password)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}
