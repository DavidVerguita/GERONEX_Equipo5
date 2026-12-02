package com.geronex.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;

/**
 * Punto de entrada del backend. @SpringBootApplication activa la configuracion
 * automatica y busca los componentes (controladores, servicios, repositorios)
 * dentro del paquete com.geronex.backend y sus subpaquetes.
 * main() se usa con el JAR (IntelliJ, VM con nginx); SpringBootServletInitializer
 * permite desplegar el mismo codigo como WAR en un Tomcat externo.
 */
@SpringBootApplication
public class GeronexApplication extends SpringBootServletInitializer {

    public static void main(String[] args) {
        SpringApplication.run(GeronexApplication.class, args);
    }
}
