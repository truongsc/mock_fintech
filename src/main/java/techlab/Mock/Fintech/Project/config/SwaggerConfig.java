package techlab.Mock.Fintech.Project.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class SwaggerConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Internal Banking Transfer System API")
                        .version("1.0.0")
                        .description("API Documentation cho hệ thống chuyển tiền nội bộ. " +
                                "Hệ thống cho phép quản lý khách hàng, tài khoản và thực hiện các giao dịch chuyển tiền.")
                        .contact(new Contact()
                                .name("TechLab")
                                .email("support@techlab.com"))
                        .license(new License()
                                .name("Apache 2.0")
                                .url("https://www.apache.org/licenses/LICENSE-2.0.html")))
                .servers(List.of(
                        new Server()
                                .url("http://localhost:8080")
                                .description("Development Server")
                ));
    }
}
