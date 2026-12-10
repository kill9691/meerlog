<?php

declare(strict_types=1);

namespace App;

use Monolog\Formatter\JsonFormatter;
use Monolog\Formatter\LineFormatter;
use Monolog\Handler\StreamHandler;
use Monolog\Level;
use Monolog\Logger;

final class Logs
{
    private const DEFAULT_LOG_DIR = '/logs';
    private const LARAVEL_DATE_FORMAT = 'Y-m-d H:i:s';

    private static ?Logger $line = null;
    private static ?Logger $json = null;

    public static function line(): Logger
    {
        if (self::$line === null) {
            $formatter = new LineFormatter(null, self::LARAVEL_DATE_FORMAT, true, true, true);
            $handler = new StreamHandler(self::logDir() . '/php-monolog/laravel.log', Level::Debug);
            $handler->setFormatter($formatter);
            self::$line = new Logger('local', [$handler]);
        }
        return self::$line;
    }

    public static function json(): Logger
    {
        if (self::$json === null) {
            $formatter = new JsonFormatter();
            $formatter->includeStacktraces(true);
            $handler = new StreamHandler(self::logDir() . '/php-json/app.json', Level::Debug);
            $handler->setFormatter($formatter);
            self::$json = new Logger('demo', [$handler]);
        }
        return self::$json;
    }

    public static function info(string $message, array $context = []): void
    {
        self::line()->info($message, $context);
        self::json()->info($message, $context);
    }

    public static function warning(string $message, array $context = []): void
    {
        self::line()->warning($message, $context);
        self::json()->warning($message, $context);
    }

    public static function error(string $message, \Throwable $exception, array $context = []): void
    {
        self::line()->error($message, $context + ['exception' => $exception]);
        self::json()->error($message, $context + ['exception' => $exception]);
    }

    public static function prepareErrorLogDir(): void
    {
        $errorLog = (string) ini_get('error_log');
        if ($errorLog === '') {
            return;
        }
        $dir = dirname($errorLog);
        if (!is_dir($dir)) {
            mkdir($dir, 0777, true);
        }
    }

    private static function logDir(): string
    {
        $dir = getenv('LOG_DIR');
        if ($dir === false || $dir === '') {
            return self::DEFAULT_LOG_DIR;
        }
        return rtrim($dir, '/');
    }
}
