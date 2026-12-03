package ru.seleznev.catalog

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import ru.seleznev.contracts.GrpcEndpoint

@SpringBootApplication
class CatalogApplication

fun main(args: Array<String>) {
    val context = runApplication<CatalogApplication>(*args)
    context.getBean(GrpcEndpoint::class.java).awaitTermination()
}
