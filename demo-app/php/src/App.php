<?php

declare(strict_types=1);

namespace App;

use App\Orders\OrderService;

final class App
{
    public function __construct(private readonly OrderService $orders = new OrderService())
    {
    }

    public function handle(string $path): void
    {
        match ($path) {
            '/ok' => $this->ok(),
            '/error' => $this->error(),
            '/boom' => $this->boom(),
            '/warn' => $this->warn(),
            default => $this->notFound($path),
        };
    }

    private function ok(): void
    {
        $orderId = $this->orders->place('WELCOME');
        Logs::info('주문 완료 order placed', ['orderId' => $orderId]);
        self::send(200, 'ok');
    }

    private function error(): void
    {
        try {
            $this->orders->placeWithExpiredCoupon();
            self::send(200, 'ok');
        } catch (\Throwable $e) {
            Logs::error('주문 처리 실패 order failed', $e, ['path' => '/error']);
            self::send(500, 'error');
        }
    }

    private function boom(): void
    {
        http_response_code(500);
        $this->orders->ship(7);
    }

    private function warn(): void
    {
        $price = $this->orders->priceOf('MEER-HOODIE');
        Logs::warning('가격 정보 없음 price missing', ['sku' => 'MEER-HOODIE', 'price' => $price]);
        self::send(200, 'warn');
    }

    private function notFound(string $path): void
    {
        Logs::warning('없는 주소 not found', ['path' => $path]);
        self::send(404, 'not found');
    }

    private static function send(int $status, string $body): void
    {
        http_response_code($status);
        header('Content-Type: text/plain; charset=utf-8');
        echo $body, "\n";
    }
}
