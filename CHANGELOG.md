# Changelog

## [1.3.0](https://github.com/JSamuelAP/oikonomia-api/compare/v1.2.0...v1.3.0) (2026-12-11)


### Features

* añadir logs estructurados con eventos de negocio y seguridad ([#81](https://github.com/JSamuelAP/oikonomia-api/issues/81)) ([#84](https://github.com/JSamuelAP/oikonomia-api/issues/84)) ([598f6a2](https://github.com/JSamuelAP/oikonomia-api/commit/598f6a207cbd362f37e90139d477786f727ddf19))
* dashboards, alertas y tail sampling como código ([#87](https://github.com/JSamuelAP/oikonomia-api/issues/87)) ([c869a6c](https://github.com/JSamuelAP/oikonomia-api/commit/c869a6ce97b477c4564d6a2ffa50596b4d20734c))
* exportar trazas, métricas y logs con OpenTelemetry ([#82](https://github.com/JSamuelAP/oikonomia-api/issues/82)) ([#86](https://github.com/JSamuelAP/oikonomia-api/issues/86)) ([9b74683](https://github.com/JSamuelAP/oikonomia-api/commit/9b746836d9e4cca6ca23178f5978682c855b3a97))

## [1.2.0](https://github.com/JSamuelAP/oikonomia-api/compare/v1.1.1...v1.2.0) (2026-12-10)


### Features

* exponer Location y WWW-Authenticate y añadir RateLimit-Reset en las respuestas ([#75](https://github.com/JSamuelAP/oikonomia-api/issues/75)) ([#78](https://github.com/JSamuelAP/oikonomia-api/issues/78)) ([adbd663](https://github.com/JSamuelAP/oikonomia-api/commit/adbd66381d324adc9f5291cd62413e429750bfb6))
* permitir renombrar categorías ([#73](https://github.com/JSamuelAP/oikonomia-api/issues/73)) ([9db939e](https://github.com/JSamuelAP/oikonomia-api/commit/9db939e5faeda8cba443bb42904ba09d8b6f76c3))


### Bug Fixes

* responder 409 a duplicados concurrentes y 404 al borrar un recurso ya borrado ([#79](https://github.com/JSamuelAP/oikonomia-api/issues/79)) ([1045d26](https://github.com/JSamuelAP/oikonomia-api/commit/1045d26ff5bc71b25e0195de2b62ecb9a91d4bce))
* responder con el status correcto a los errores de Spring y registrar los inesperados ([#80](https://github.com/JSamuelAP/oikonomia-api/issues/80)) ([9db8426](https://github.com/JSamuelAP/oikonomia-api/commit/9db84268e3f0847934da6e8b006ac1dac9325d55))

## [1.1.1](https://github.com/JSamuelAP/oikonomia-api/compare/v1.1.0...v1.1.1) (2026-12-07)


### Bug Fixes

* corregir el puerto de la API y de la BD en la configuración local ([#61](https://github.com/JSamuelAP/oikonomia-api/issues/61)) ([863708b](https://github.com/JSamuelAP/oikonomia-api/commit/863708bf92bec765efacee5520e5e2cddaea3b37))
* igualar la recarga del rate limit de login a su capacidad ([#66](https://github.com/JSamuelAP/oikonomia-api/issues/66)) ([a86a0e4](https://github.com/JSamuelAP/oikonomia-api/commit/a86a0e4a85f77abd87cde5e548ef214437b7fddb))


### Documentation

* documentar el flujo de desarrollo con agentes ([#48](https://github.com/JSamuelAP/oikonomia-api/issues/48)) ([9631374](https://github.com/JSamuelAP/oikonomia-api/commit/96313744f5eb61656a6596f53af29704cd102d82))
* migrar las plantillas de issues a formularios y mejorar la de PR ([#58](https://github.com/JSamuelAP/oikonomia-api/issues/58)) ([fa2f532](https://github.com/JSamuelAP/oikonomia-api/commit/fa2f532ee7d67b5ac08c61ddfd6fbc72a676d1cd))
* reescribir AGENTS.md para agentes ([#45](https://github.com/JSamuelAP/oikonomia-api/issues/45)) ([47ee767](https://github.com/JSamuelAP/oikonomia-api/commit/47ee767a22e97adba5dc26e917264168ce3cfc30))
* reescribir el README para el portafolio ([#64](https://github.com/JSamuelAP/oikonomia-api/issues/64)) ([ba39dfd](https://github.com/JSamuelAP/oikonomia-api/commit/ba39dfd8d5b86694dbe0efa09dd8df77b46e8ae0))
