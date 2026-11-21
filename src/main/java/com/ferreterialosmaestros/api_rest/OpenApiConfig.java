package com.ferreterialosmaestros.api_rest;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.context.annotation.Configuration;

// Datos generales que muestra Swagger UI (http://localhost:8080/swagger-ui/index.html)
@Configuration
@OpenAPIDefinition(
    info = @Info(
        title = "API Ferretería Los Maestros",
        version = "v1",
        description = "Backend de la tienda online: catálogo, órdenes (boletas), usuarios, cuenta corriente con abonos "
            + "y datos de transferencia. Para probar las rutas privadas: ejecuta POST /api/v1/auth/login, copia el campo "
            + "\"token\" de la respuesta y pégalo en el botón Authorize. El token dura 5 minutos; se renueva con /auth/refresh.",
        contact = @Contact(name = "Equipo Ferretería Los Maestros - DSY1104")),
    servers = @Server(url = "/", description = "Servidor local"),
    tags = {
        @Tag(name = "Autenticación", description = "Login con JWT, registro de clientes, renovación del token y cierre de sesión"),
        @Tag(name = "Productos", description = "Catálogo. Leer es público; crear, editar y eliminar solo ADMIN"),
        @Tag(name = "Órdenes", description = "Compras de los clientes (tablas boleta y detalle_boleta)"),
        @Tag(name = "Usuarios", description = "Mantenedor de usuarios y cuentas corrientes. Solo ADMIN"),
        @Tag(name = "Abonos", description = "Pagos a la cuenta corriente con su medio de pago"),
        @Tag(name = "Transferencia", description = "Cuenta bancaria que se le muestra al cliente al pagar con transferencia")
    })
public class OpenApiConfig {
}
