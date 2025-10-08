package org.san.grpc;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class GRpcApplication {

  public static void main(String[] args) {
    SpringApplication.run(GRpcApplication.class, args);
  }

}
