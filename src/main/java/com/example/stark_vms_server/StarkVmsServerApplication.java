package com.example.stark_vms_server;

import com.example.stark_vms_server.config.StorageProviderProperties;
import com.example.stark_vms_server.config.document.OcrProperties;
import com.example.stark_vms_server.config.tracking.SimulatorProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableScheduling
@ConfigurationPropertiesScan(basePackageClasses = SimulatorProperties.class)
@EnableConfigurationProperties({
        OcrProperties.class,
        StorageProviderProperties.class
})

public class StarkVmsServerApplication {

	public static void main(String[] args) {
		SpringApplication.run(StarkVmsServerApplication.class, args);
	}

}
