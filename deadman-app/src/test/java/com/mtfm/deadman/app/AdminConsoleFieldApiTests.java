package com.mtfm.deadman.app;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

@SpringBootTest(properties = {
        "deadman.bootstrap.admin-enabled=true",
        "deadman.bootstrap.super-admin-username=console-test-admin",
        "deadman.bootstrap.super-admin-password=ConsoleTest!1234"
})
@ActiveProfiles("test")
class AdminConsoleFieldApiTests {

    @Autowired
    WebApplicationContext context;

    @Autowired
    JsonMapper json;

    @Test
    void departmentAndPositionExposeConsoleFieldsAndRejectParentCycles() throws Exception {
        MockMvc mvc = mvc();
        String bearer = login(mvc, "console-test-admin", "ConsoleTest!1234");
        String adminId = findUserId(mvc, bearer, "console-test-admin");
        String suffix = uniqueSuffix();

        JsonNode created = call(
                mvc,
                post("/api/departments")
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                        {"deptCode":"GAP_DEPT_%s","deptName":"Gap Department","sortOrder":3,"status":1,\
                                        "managerUserId":"%s","phone":"010-88886666","description":"负责组织协同","capacity":12}
                                        """
                                        .formatted(suffix, adminId)));
        String parentId = created.path("id").asString();
        assertEquals("010-88886666", created.path("phone").asString());
        assertEquals("负责组织协同", created.path("description").asString());
        assertEquals(12, created.path("capacity").asInt());
        assertEquals(adminId, created.path("managerUserId").asString());
        assertEquals(adminId, created.path("manager").path("id").asString());
        assertFalse(created.path("manager").path("code").asString("").isBlank());
        assertFalse(created.path("manager").path("name").asString("").isBlank());

        JsonNode listed = findById(call(mvc, get("/api/departments").header("Authorization", bearer)), parentId);
        assertEquals("010-88886666", listed.path("phone").asString());
        assertEquals(adminId, listed.path("managerUserId").asString());

        String childId = call(
                mvc,
                post("/api/departments")
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                        {"parentId":"%s","deptCode":"GAP_CHILD_%s","deptName":"Gap Child"}
                                        """
                                        .formatted(parentId, suffix)))
                .path("id")
                .asString();

        String cycleMsg = fail(
                mvc,
                put("/api/departments/{id}", parentId)
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentId\":\"%s\"}".formatted(childId)));
        assertTrue(cycleMsg.contains("环"), cycleMsg);

        String selfMsg = fail(
                mvc,
                put("/api/departments/{id}", parentId)
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentId\":\"%s\"}".formatted(parentId)));
        assertTrue(selfMsg.contains("自身"), selfMsg);

        JsonNode cleared = call(
                mvc,
                put("/api/departments/{id}", parentId)
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"managerUserId\":0,\"phone\":\"\"}"));
        assertTrue(cleared.path("managerUserId").isNull() || cleared.path("managerUserId").isMissingNode());
        assertTrue(cleared.path("manager").isNull() || cleared.path("manager").isMissingNode());
        assertTrue(cleared.path("phone").isNull()
                || cleared.path("phone").isMissingNode()
                || cleared.path("phone").asString().isBlank());

        JsonNode position = call(
                mvc,
                post("/api/positions")
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                        {"positionCode":"GAP_POS_%s","positionName":"Gap Position","grade":"M2",\
                                        "description":"负责职级序列验证","capacity":4,"globalScope":true}
                                        """
                                        .formatted(suffix)));
        assertTrue(position.path("departmentId").isNull() || position.path("departmentId").isMissingNode());
        assertEquals("M2", position.path("grade").asString());
        assertEquals("负责职级序列验证", position.path("description").asString());
        assertEquals(4, position.path("capacity").asInt());
        assertEquals(
                "M2",
                call(mvc, get("/api/positions/{id}", position.path("id").asString()).header("Authorization", bearer))
                        .path("grade")
                        .asString());
    }

    @Test
    void lastLoginFieldsAppearOnLoginProfileAndUserListAfterRealSignIn() throws Exception {
        MockMvc mvc = mvc();
        String admin = login(mvc, "console-test-admin", "ConsoleTest!1234");
        String suffix = uniqueSuffix();
        String username = "gap-login-" + suffix.toLowerCase();
        String roleId = call(
                mvc,
                post("/api/roles")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                        {"roleCode":"GAP_LOGIN_%s","roleName":"Gap Login","permissionCodes":["user:profile:read"]}
                                        """
                                        .formatted(suffix)))
                .path("id")
                .asString();
        String userId = call(
                mvc,
                post("/api/users")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                        {"username":"%s","password":"GapLogin!1234","nickname":"Gap Login User","roleIds":["%s"]}
                                        """
                                        .formatted(username, roleId)))
                .path("id")
                .asString();

        JsonNode before = call(mvc, get("/api/users/{id}", userId).header("Authorization", admin));
        assertTrue(isBlank(before.path("lastLoginTime")), before.toString());
        assertTrue(isBlank(before.path("lastLoginIp")), before.toString());
        JsonNode listedBefore = findUserRecord(mvc, admin, userId);
        assertTrue(isBlank(listedBefore.path("lastLoginTime")), listedBefore.toString());
        assertTrue(isBlank(listedBefore.path("lastLoginIp")), listedBefore.toString());

        JsonNode token = loginRaw(mvc, username, "GapLogin!1234", "10.20.30.40");
        assertFalse(isBlank(token.path("lastLoginTime")), token.toString());
        assertEquals("10.20.30.40", token.path("lastLoginIp").asString());

        String bearer = "Bearer " + token.path("accessToken").asString();
        JsonNode me = call(mvc, get("/api/users/me").header("Authorization", bearer));
        assertEquals("10.20.30.40", me.path("lastLoginIp").asString());
        assertFalse(isBlank(me.path("lastLoginTime")), me.toString());

        JsonNode after = call(mvc, get("/api/users/{id}", userId).header("Authorization", admin));
        assertEquals("10.20.30.40", after.path("lastLoginIp").asString());
        assertEquals(asJson(me.path("lastLoginTime")), asJson(after.path("lastLoginTime")));
        JsonNode listedAfter = findUserRecord(mvc, admin, userId);
        assertEquals("10.20.30.40", listedAfter.path("lastLoginIp").asString());
        assertEquals(asJson(after.path("lastLoginTime")), asJson(listedAfter.path("lastLoginTime")));
    }

    @Test
    void notificationsSupportCategoryDepartmentAndPositionTargetsWithRealReadRates() throws Exception {
        MockMvc mvc = mvc();
        String bearer = login(mvc, "console-test-admin", "ConsoleTest!1234");
        String adminId = findUserId(mvc, bearer, "console-test-admin");
        String suffix = uniqueSuffix();

        String departmentId = call(
                mvc,
                post("/api/departments")
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                        {"deptCode":"GAP_MSG_DEPT_%s","deptName":"Gap Message Dept"}
                                        """
                                        .formatted(suffix)))
                .path("id")
                .asString();
        call(
                mvc,
                put("/api/departments/{id}/users", departmentId)
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userIds\":[\"%s\"]}".formatted(adminId)));

        String positionId = call(
                mvc,
                post("/api/positions")
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                        {"positionCode":"GAP_MSG_POS_%s","positionName":"Gap Message Position","globalScope":true}
                                        """
                                        .formatted(suffix)))
                .path("id")
                .asString();
        call(
                mvc,
                put("/api/positions/{id}/users", positionId)
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userIds\":[\"%s\"]}".formatted(adminId)));

        String deptTitle = "Gap dept notice " + suffix;
        call(
                mvc,
                post("/api/notifications/send")
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                        {"title":"%s","content":"Department audience","targetType":2,"departmentIds":["%s"],\
                                        "category":"notice","priority":"normal"}
                                        """
                                        .formatted(deptTitle, departmentId)));

        String todoTitle = "Gap position todo " + suffix;
        JsonNode sent = call(
                mvc,
                post("/api/notifications/send")
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                        {"title":"%s","content":"Position audience","targetType":3,"positionIds":["%s"],\
                                        "category":"todo","priority":"urgent"}
                                        """
                                        .formatted(todoTitle, positionId)));
        assertTrue(sent.path("recipientCount").asInt() >= 1);

        JsonNode noticeInbox = findInboxByTitle(
                call(mvc, get("/api/notifications/inbox").param("category", "notice").header("Authorization", bearer)),
                deptTitle);
        assertEquals("notice", noticeInbox.path("category").asString());
        assertNullOrMissing(findInboxByTitleOrNull(
                call(mvc, get("/api/notifications/inbox").param("category", "notice").header("Authorization", bearer)),
                todoTitle));

        JsonNode todoInbox = findInboxByTitle(
                call(mvc, get("/api/notifications/inbox").param("category", "todo").header("Authorization", bearer)),
                todoTitle);
        assertEquals("todo", todoInbox.path("category").asString());
        assertEquals("urgent", todoInbox.path("priority").asString());
        assertEquals(3, todoInbox.path("targetType").asInt());

        JsonNode sentTodo = findSentByTitle(
                call(mvc, get("/api/notifications/sent").param("category", "todo").header("Authorization", bearer)),
                todoTitle);
        assertEquals(0, sentTodo.path("readCount").asInt());
        assertEquals(1.0d, sentTodo.path("deliveryRate").asDouble(), 0.0001);
        assertEquals(0.0d, sentTodo.path("readRate").asDouble(), 0.0001);
        assertEquals(0.0d, sentTodo.path("readRate24h").asDouble(), 0.0001);

        call(
                mvc,
                post("/api/notifications/inbox/{id}/read", todoInbox.path("recipientId").asString())
                        .header("Authorization", bearer));
        JsonNode sentAfter = findSentByTitle(
                call(mvc, get("/api/notifications/sent").param("category", "todo").header("Authorization", bearer)),
                todoTitle);
        assertEquals(1, sentAfter.path("readCount").asInt());
        assertEquals(1, sentAfter.path("readWithin24hCount").asInt());
        assertEquals(1.0d, sentAfter.path("deliveryRate").asDouble(), 0.0001);
        assertEquals(1.0d, sentAfter.path("readRate").asDouble(), 0.0001);
        assertEquals(1.0d, sentAfter.path("readRate24h").asDouble(), 0.0001);

        JsonNode stats = call(mvc, get("/api/notifications/sent/stats").header("Authorization", bearer));
        assertTrue(stats.path("sentCount").asLong() >= 2);
        assertTrue(stats.path("coverageCount").asLong() >= 2);
        assertEquals(1.0d, stats.path("averageDeliveryRate").asDouble(), 0.0001);
        assertFalse(stats.path("readRate24h").isNull());
        assertTrue(stats.path("readRate24h").asDouble() >= 0.0d);
        assertTrue(stats.path("readRate24h").asDouble() <= 1.0d);
    }

    @Test
    void dictGroupsAndItemsSupportCrudSearchAndTreeGuards() throws Exception {
        MockMvc mvc = mvc();
        String bearer = login(mvc, "console-test-admin", "ConsoleTest!1234");
        String suffix = uniqueSuffix();
        String groupCode = "GAP_DICT_" + suffix;
        JsonNode group = call(
                mvc,
                post("/api/dict-groups")
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                        {"groupCode":"%s","groupName":"Gap Dictionary %s","maxLevel":2,"remark":"console gap",\
                                        "sortOrder":8,"status":1}
                                        """
                                        .formatted(groupCode, suffix)));
        String groupId = group.path("id").asString();
        assertEquals(2, group.path("maxLevel").asInt());
        assertEquals(0, group.path("itemCount").asInt());

        JsonNode searched = findById(call(mvc, get("/api/dict-groups").param("keyword", "Gap Dictionary " + suffix)
                .header("Authorization", bearer)), groupId);
        assertEquals(groupCode, searched.path("groupCode").asString());

        JsonNode rootItem = call(
                mvc,
                post("/api/dict-groups/{id}/items", groupId)
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                        {"itemCode":"GAP_ROOT_%s","itemLabel":"Root Item","itemValue":"root","sortOrder":1,"remark":"root"}
                                        """
                                        .formatted(suffix)));
        String rootItemId = rootItem.path("id").asString();
        assertEquals(1, rootItem.path("itemLevel").asInt());

        JsonNode child = call(
                mvc,
                post("/api/dict-groups/{id}/items", groupId)
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                        {"parentId":"%s","itemCode":"GAP_CHILD_%s","itemLabel":"Child Item","itemValue":"child"}
                                        """
                                        .formatted(rootItemId, suffix)));
        String childId = child.path("id").asString();
        assertEquals(2, child.path("itemLevel").asInt());

        assertEquals(
                2,
                call(mvc, get("/api/dict-groups/{id}", groupId).header("Authorization", bearer))
                        .path("itemCount")
                        .asInt());

        fail(
                mvc,
                post("/api/dict-groups/{id}/items", groupId)
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                        {"parentId":"%s","itemCode":"GAP_LEVEL3_%s","itemLabel":"Too Deep","itemValue":"deep"}
                                        """
                                        .formatted(childId, suffix)));
        fail(
                mvc,
                put("/api/dict-groups/{groupId}/items/{itemId}", groupId, rootItemId)
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentId\":\"%s\"}".formatted(childId)));
        fail(
                mvc,
                put("/api/dict-groups/{groupId}/items/{itemId}", groupId, rootItemId)
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentId\":\"%s\"}".formatted(rootItemId)));
    }

    private MockMvc mvc() {
        return MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private String login(MockMvc mvc, String username, String password) throws Exception {
        JsonNode auth = loginRaw(mvc, username, password, null);
        assertFalse(auth.path("accessToken").asString("").isBlank());
        assertTrue(auth.path("expiresIn").asLong() > 0);
        return "Bearer " + auth.path("accessToken").asString();
    }

    private JsonNode loginRaw(MockMvc mvc, String username, String password, String remoteAddr) throws Exception {
        MockHttpServletRequestBuilder request = post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(java.util.Map.of("username", username, "password", password)));
        if (remoteAddr != null) {
            request.with(servletRequest -> {
                servletRequest.setRemoteAddr(remoteAddr);
                return servletRequest;
            });
        }
        return call(mvc, request);
    }

    private String fail(MockMvc mvc, RequestBuilder request) throws Exception {
        var response = mvc.perform(request).andReturn().getResponse();
        JsonNode result = json.readTree(response.getContentAsString());
        int code = result.path("code").asInt(0);
        assertTrue(code != 0, "expected business error, got: " + response.getContentAsString());
        return result.path("msg").asString("");
    }

    private JsonNode call(MockMvc mvc, RequestBuilder request) throws Exception {
        var response = mvc.perform(request).andReturn().getResponse();
        assertEquals(200, response.getStatus(), response.getContentAsString());
        JsonNode result = json.readTree(response.getContentAsString());
        assertEquals(0, result.path("code").asInt(-1), result.path("msg").asString());
        return result.path("data");
    }

    private String findUserId(MockMvc mvc, String bearer, String username) throws Exception {
        JsonNode page = call(mvc, get("/api/users").param("size", "100").header("Authorization", bearer));
        for (JsonNode record : page.path("records")) {
            if (username.equals(record.path("username").asString())) {
                return record.path("id").asString();
            }
        }
        throw new AssertionError("user not found: " + username);
    }

    private JsonNode findUserRecord(MockMvc mvc, String bearer, String userId) throws Exception {
        JsonNode page = call(mvc, get("/api/users").param("size", "100").header("Authorization", bearer));
        return findById(page.path("records"), userId);
    }

    private JsonNode findById(JsonNode arrayOrPage, String id) {
        JsonNode array = arrayOrPage.isArray() ? arrayOrPage : arrayOrPage.path("records");
        for (JsonNode record : array) {
            if (id.equals(record.path("id").asString())) {
                return record;
            }
        }
        throw new AssertionError("record not found: " + id + " in " + arrayOrPage);
    }

    private JsonNode findInboxByTitle(JsonNode page, String title) {
        JsonNode found = findInboxByTitleOrNull(page, title);
        assertNotNull(found, "inbox message not found: " + title + " in " + page);
        return found;
    }

    private JsonNode findInboxByTitleOrNull(JsonNode page, String title) {
        for (JsonNode record : page.path("records")) {
            if (title.equals(record.path("title").asString())) {
                return record;
            }
        }
        return null;
    }

    private void assertNullOrMissing(JsonNode node) {
        assertTrue(node == null || node.isNull() || node.isMissingNode());
    }

    private JsonNode findSentByTitle(JsonNode page, String title) {
        for (JsonNode record : page.path("records")) {
            if (title.equals(record.path("title").asString())) {
                return record;
            }
        }
        throw new AssertionError("sent message not found: " + title + " in " + page);
    }

    private static boolean isBlank(JsonNode node) {
        return node == null || node.isNull() || node.isMissingNode() || node.asString("").isBlank();
    }

    private static String asJson(JsonNode node) {
        return node == null || node.isNull() || node.isMissingNode() ? "" : node.toString();
    }

    private static String uniqueSuffix() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }
}
