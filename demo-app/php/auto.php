<?php

declare(strict_types=1);

require __DIR__ . '/vendor/autoload.php';

if (getenv('DEMO_AUTO_LOG') !== 'true') {
    exit(0);
}

App\Logs::prepareErrorLogDir();
(new App\AutoLogger())->run();
