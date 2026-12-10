FROM composer:2.11.3@sha256:faffbcaa22e8687143d4d26d474105f78a9ab13cd2835e3292b52d2768d75e50 AS build
WORKDIR /app
COPY composer.json composer.lock ./
RUN composer install --no-dev --no-interaction --no-progress --no-autoloader --no-scripts
COPY src ./src
RUN composer dump-autoload --no-dev --optimize --no-interaction

FROM php:8.5.13-cli-alpine@sha256:4ed2b01b67270546ce31cb7db717cc2c9e838d3119f7720a7d38d68758bab86b
WORKDIR /app
COPY --from=build /app/vendor ./vendor
COPY src ./src
COPY public ./public
COPY auto.php php.ini ./
EXPOSE 8084
CMD ["sh", "-c", "php -c /app/php.ini /app/auto.php & exec php -c /app/php.ini -S 0.0.0.0:8084 /app/public/index.php"]
