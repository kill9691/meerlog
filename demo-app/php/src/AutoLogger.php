<?php

declare(strict_types=1);

namespace App;

use App\Orders\OrderService;

final class AutoLogger
{
    private const INTERVAL_SECONDS = 10;
    private const MAX_LOGS_PER_INTERVAL = 3;

    public function __construct(private readonly OrderService $orders = new OrderService())
    {
    }

    public function run(): void
    {
        while (true) {
            sleep(self::INTERVAL_SECONDS);
            $count = random_int(0, self::MAX_LOGS_PER_INTERVAL);
            for ($i = 0; $i < $count; $i++) {
                $this->logOne(random_int(0, 99));
            }
        }
    }

    private function logOne(int $percent): void
    {
        if ($percent < 5) {
            try {
                $this->orders->placeWithExpiredCoupon();
            } catch (\Throwable $e) {
                Logs::error('Order failed', $e);
            }
        } elseif ($percent < 10) {
            $this->orders->priceOf('MEER-HOODIE');
        } elseif ($percent < 20) {
            Logs::warning(sprintf('Slow response: %dms', 1000 + $percent * 10));
        } elseif ($percent < 25) {
            error_log(sprintf('cache miss: key=%d', $percent));
        } else {
            Logs::info(sprintf('Order loaded: %d', $percent));
        }
    }
}
