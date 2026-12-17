package com.enterprise.scaffold.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** mustChangePassword 须贯通 Redis 快照与远程鉴权的 JSON 序列化；旧快照缺字段时默认为 false。 */
public class LoginUserTest {

    @Test
    public void mustChangePasswordRoundTripsThroughJson() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        LoginUser user = new LoginUser();
        user.setUserId(1L);
        user.setUsername("bootstrap-admin");
        user.setMustChangePassword(true);

        String json = mapper.writeValueAsString(user);
        assertTrue(json.contains("\"mustChangePassword\":true"), json);
        assertTrue(mapper.readValue(json, LoginUser.class).isMustChangePassword());
    }

    @Test
    public void oldSnapshotWithoutFieldDefaultsToFalse() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        LoginUser user = mapper.readValue(
                "{\"userId\":2,\"username\":\"someone\",\"superAdmin\":false,\"roles\":[],\"permissions\":[]}",
                LoginUser.class);
        assertFalse(user.isMustChangePassword());
    }
}
