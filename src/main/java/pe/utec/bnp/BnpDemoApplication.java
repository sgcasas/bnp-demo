package pe.utec.bnp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

// Manejamos un DataSource por escala (ver ScaleDataSources), así que excluimos el
// DataSource único que Spring Boot intentaría autoconfigurar a partir de spring.datasource.*
@SpringBootApplication(exclude = DataSourceAutoConfiguration.class)
@ConfigurationPropertiesScan
public class BnpDemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(BnpDemoApplication.class, args);
    }

}
