<?php

declare(strict_types=1);

namespace App\Orders;

final class PriceCalculator
{
    public const EXPIRED_COUPON = 'XMAS-2025';
    private const COUPON_RATE = 0.1;

    public function total(array $items, ?string $coupon): int
    {
        $sum = 0;
        foreach ($items as $item) {
            $sum += $item['price'] * $item['quantity'];
        }
        return $this->applyCoupon($sum, $coupon);
    }

    private function applyCoupon(int $sum, ?string $coupon): int
    {
        if ($coupon === self::EXPIRED_COUPON) {
            throw new CouponExpiredException(sprintf('쿠폰이 만료되었습니다 coupon expired: %s', $coupon));
        }
        if ($coupon === null) {
            return $sum;
        }
        return (int) round($sum * (1 - self::COUPON_RATE));
    }
}
