package ru.seleznev.users

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import ru.seleznev.contracts.GrpcEndpoint

@SpringBootApplication
class UsersApplication

fun main(args: Array<String>) {
    val context = runApplication<UsersApplication>(*args)
    context.getBean(GrpcEndpoint::class.java).awaitTermination()
}
