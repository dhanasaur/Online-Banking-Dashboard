package com.banking;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/*
 * Main entry point for the Online Banking Dashboard application.
 * This Spring Boot application provides RESTful APIs for managing
 * bank accounts and financial transactions.
 */

@SpringBootApplication
public class OnlineBankingApplication 
{
    public static void main(String[] args)
    {
       SpringApplication.run(OnlineBankingApplication.class, args);
    }
}
