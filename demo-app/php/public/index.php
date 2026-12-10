<?php

declare(strict_types=1);

require __DIR__ . '/../vendor/autoload.php';

App\Logs::prepareErrorLogDir();

$path = (string) parse_url($_SERVER['REQUEST_URI'] ?? '/', PHP_URL_PATH);
(new App\App())->handle($path);
