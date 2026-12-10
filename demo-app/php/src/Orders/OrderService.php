<?php

declare(strict_types=1);

namespace App\Orders;

use App\Shipping\ShippingClient;
use Monolog\Handler\NullHandler;
use Monolog\Logger;

final class OrderService
{
    private const SAMPLE_ITEMS = [
        ['sku' => 'MEER-MUG', 'price' => 12000, 'quantity' => 2],
        ['sku' => 'MEER-STICKER', 'price' => 3000, 'quantity' => 5],
    ];

    private readonly Logger $audit;

    public function __construct(private readonly ShippingClient $shipping = new ShippingClient())
    {
        $this->audit = new Logger(
            'audit',
            [new NullHandler()],
            [new OrderTotalProcessor(new PriceCalculator())],
        );
    }

    public function place(?string $coupon): int
    {
        $orderId = random_int(1000, 9999);
        $order = ['id' => $orderId, 'items' => self::SAMPLE_ITEMS, 'coupon' => $coupon];
        $this->audit->info('order placed', ['order' => $order]);
        return $orderId;
    }

    public function placeWithExpiredCoupon(): int
    {
        return $this->place(PriceCalculator::EXPIRED_COUPON);
    }

    public function ship(int $orderId): string
    {
        return $this->shipping->createLabel($orderId, 'MEER-HOODIE');
    }

    public function priceOf(string $sku): int
    {
        $prices = ['MEER-MUG' => 12000];
        return (int) $prices[$sku];
    }
}
