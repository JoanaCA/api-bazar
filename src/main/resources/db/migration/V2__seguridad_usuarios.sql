-- Usuarios de la aplicacion para autenticacion y autorizacion (Spring Security + JWT).
-- No se insertan usuarios aqui: el primer ADMIN lo crea la aplicacion al arrancar a partir de variables de entorno,
-- para que ninguna contrasena (ni siquiera su hash) viva en el repositorio.

CREATE TABLE usuario (
    id_usuario BIGINT      NOT NULL AUTO_INCREMENT,
    username   VARCHAR(50) NOT NULL,
    password   VARCHAR(100) NOT NULL,
    rol        VARCHAR(20) NOT NULL,
    activo     BOOLEAN     NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id_usuario),
    CONSTRAINT uk_usuario_username UNIQUE (username),
    CONSTRAINT ck_usuario_rol CHECK (rol IN ('ADMIN', 'VENDEDOR'))
) ENGINE = InnoDB;
