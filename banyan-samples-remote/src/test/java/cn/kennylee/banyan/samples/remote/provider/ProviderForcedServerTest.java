package cn.kennylee.banyan.samples.remote.provider;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 服务端：注解三态开关优先于 yaml。
 *
 * @author kennylee
 * @since 0.1.0
 */
@SpringBootTest(classes = ProviderApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = "spring.profiles.active=server-off")
@AutoConfigureMockMvc
class ProviderForcedServerTest {

    @Autowired
    private MockMvc mockMvc;

    /**
     * yaml 关闭时，注解强制开启的接口仍然生成映射。
     *
     * @throws Exception 请求失败
     */
    @Test
    void annotationEnablesServer() throws Exception {
        mockMvc.perform(get("/remote/forced"))
                .andExpect(status().isOk())
                .andExpect(content().string("forced"));
    }

    /**
     * 未强制开启的接口不生成映射。
     *
     * @throws Exception 请求失败
     */
    @Test
    void leavesFollowingInterfacesDisabled() throws Exception {
        mockMvc.perform(post("/remote/echo")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"hello\"}"))
                .andExpect(status().isNotFound());
    }
}
