package com.mtfm.deadman.app;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

@SpringBootTest(properties = {
        "deadman.bootstrap.admin-enabled=true",
        "deadman.bootstrap.super-admin-username=console-test-admin",
        "deadman.bootstrap.super-admin-password=ConsoleTest!1234"
})
@ActiveProfiles("test")
class AdminConsoleApiTests {
    @Autowired
    WebApplicationContext context;
    @Autowired
    JsonMapper json;

    @Test
    void authenticatedConsoleReadsInstalledComponentsAndPersistsOrganizationChanges() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String bearer = login(mvc, "console-test-admin", "ConsoleTest!1234");
        JsonNode components = call(mvc, get("/api/components"));
        assertTrue(components.isArray());
        assertEquals("client", components.get(0).path("code").asString());
        JsonNode about = call(mvc, get("/api/components/about").header("Authorization", bearer));
        assertEquals("deadman-admin", about.path("name").asString());
        assertFalse(about.path("version").asString("").isBlank());

        String department = call(mvc, post("/api/departments").header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content(
                        """
                                {"deptCode":"CONSOLE_TEAM","deptName":"Console Team","details":{"alias":"CT","kind":"department"}}
                                """))
                .path("id").asString();
        String position = call(mvc, post("/api/positions").header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content(
                        """
                                {"departmentId":"%s","positionCode":"CONSOLE_POSITION","positionName":"Console Position","grade":"P3","capacity":2}
                                """
                                .formatted(department)))
                .path("id").asString();
        String role = call(mvc, post("/api/roles").header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"roleCode":"CONSOLE_ROLE","roleName":"Console Role","permissionCodes":[]}
                        """)).path("id").asString();
        byte[] png = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/lOYAAAAASUVORK5CYII=");
        String avatar = call(mvc, multipart("/api/files/upload")
                .file(new MockMultipartFile("file", "avatar.png", "image/png", png))
                .param("bizType", "avatar").header("Authorization", bearer)).path("id").asString();
        String user = call(mvc, post("/api/users").header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content(
                        """
                                {"username":"console-test-user","password":"ConsoleTest!5678","departmentIds":["%s"],"primaryDepartmentId":"%s","positionBindings":[{"departmentId":"%s","positionId":"%s"}],"roleIds":["%s"],"avatarFileId":"%s"}
                                """
                                .formatted(department, department, department, position, role, avatar)))
                .path("id").asString();
        assertEquals(avatar, call(mvc, get("/api/users/{id}", user)
                .header("Authorization", bearer)).path("avatarFileId").asString());
        JsonNode avatarUrls = call(mvc, post("/api/files/urls").header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"fileIds":["%s"]}
                        """.formatted(avatar)));
        assertEquals(avatar, avatarUrls.get(0).path("fileId").asString());
        assertFalse(avatarUrls.get(0).path("accessUrl").asString("").isBlank());
        assertEquals(user, call(mvc, get("/api/positions/{id}/users", position)
                .header("Authorization", bearer)).get(0).path("userId").asString());
        assertEquals(1, call(mvc, get("/api/positions/{id}", position)
                .header("Authorization", bearer)).path("memberCount").asInt());
        assertEquals("P3", call(mvc, get("/api/positions/{id}", position)
                .header("Authorization", bearer)).path("grade").asString());
        assertTrue(call(mvc, get("/api/roles/audit").header("Authorization", bearer))
                .path("records").size() > 0);

        String group = call(mvc, post("/api/departments").header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content(
                        """
                                {"parentId":"%s","deptCode":"CONSOLE_GROUP","deptName":"Console Group","details":{"kind":"group","capacity":2}}
                                """
                                .formatted(department)))
                .path("id").asString();
        call(mvc, put("/api/departments/{id}/members", group).header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"members":[{"userId":"%s","tag":"Core member"}]}
                        """.formatted(user)));
        JsonNode member = call(mvc, get("/api/departments/{id}/members", group)
                .header("Authorization", bearer)).get(0);
        assertEquals(user, member.path("userId").asString());
        assertEquals("Core member", member.path("tag").asString());
        assertFalse(member.path("joinedAt").asString("").isBlank());

        call(mvc, post("/api/notifications/send").header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"title":"Console notice","content":"Console message","targetType":4,"structuredContent":"[]"}
                        """));
        JsonNode received = call(mvc, get("/api/notifications/inbox")
                .header("Authorization", bearer)).path("records").get(0);
        assertEquals("Console notice", received.path("title").asString());
        assertEquals("[]", received.path("structuredContent").asString());
        String recipientId = received.path("recipientId").asString();
        call(mvc, post("/api/notifications/inbox/{id}/read", recipientId).header("Authorization", bearer));
        call(mvc, post("/api/notifications/inbox/{id}/unread", recipientId).header("Authorization", bearer));
        call(mvc, post("/api/notifications/inbox/delete").header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"recipientIds":["%s"]}
                        """.formatted(recipientId)));
        assertTrue(call(mvc, get("/api/notifications/inbox").header("Authorization", bearer))
                .path("records").isEmpty());
    }

    @Test
    void restrictedAdministratorCanReadDepartmentsButCannotModifyThemOrSendNotifications() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String admin = login(mvc, "console-test-admin", "ConsoleTest!1234");
        String role = call(mvc, post("/api/roles").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content(
                        """
                                {"roleCode":"CONSOLE_READER","roleName":"Console Reader","permissionCodes":["auth:permissions:read","user:profile:read","dept:list:read"]}
                                """))
                .path("id").asString();
        call(mvc, post("/api/users").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"username":"console-test-reader","password":"ConsoleReader!1234","roleIds":["%s"]}
                        """.formatted(role)));

        String reader = login(mvc, "console-test-reader", "ConsoleReader!1234");
        JsonNode authority = call(mvc, get("/api/auth/permissions").header("Authorization", reader));
        assertFalse(authority.path("superAdmin").asBoolean(true));
        assertEquals("console-test-reader", call(mvc, get("/api/users/me")
                .header("Authorization", reader)).path("username").asString());
        assertTrue(call(mvc, get("/api/departments").header("Authorization", reader)).isArray());

        deny(mvc, get("/api/users").header("Authorization", reader));
        deny(mvc, post("/api/departments").header("Authorization", reader)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"deptCode":"UNAUTHORIZED_DEPT","deptName":"Unauthorized"}
                        """));
        deny(mvc, post("/api/notifications/send").header("Authorization", reader)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"title":"Unauthorized","content":"Unauthorized","targetType":4}
                        """));
    }

    private String login(MockMvc mvc, String username, String password) throws Exception {
        JsonNode auth = call(mvc, post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(java.util.Map.of("username", username, "password", password))));
        assertFalse(auth.path("accessToken").asString("").isBlank());
        assertTrue(auth.path("expiresIn").asLong() > 0);
        return "Bearer " + auth.path("accessToken").asString();
    }

    private void deny(MockMvc mvc, RequestBuilder request) throws Exception {
        var response = mvc.perform(request).andReturn().getResponse();
        assertEquals(403, response.getStatus());
        assertEquals(40300, json.readTree(response.getContentAsString()).path("code").asInt(-1));
    }

    private JsonNode call(MockMvc mvc, RequestBuilder request) throws Exception {
        var response = mvc.perform(request).andReturn().getResponse();
        assertEquals(200, response.getStatus());
        JsonNode result = json.readTree(response.getContentAsString());
        assertEquals(0, result.path("code").asInt(-1), result.path("msg").asString());
        return result.path("data");
    }
}
