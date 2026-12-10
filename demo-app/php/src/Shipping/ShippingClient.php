<?php

declare(strict_types=1);

namespace App\Shipping;

final class ShippingClient
{
    public function createLabel(int $orderId, string $sku): string
    {
        $address = $this->addressOf($orderId);
        return sprintf('%s/%s/%d', $address, $sku, $orderId);
    }

    private function addressOf(int $orderId): string
    {
        throw new \LogicException(sprintf('배송지가 없습니다 address missing: order %d', $orderId));
    }
}
