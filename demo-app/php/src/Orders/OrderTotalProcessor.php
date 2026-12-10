<?php

declare(strict_types=1);

namespace App\Orders;

use Monolog\LogRecord;
use Monolog\Processor\ProcessorInterface;

final class OrderTotalProcessor implements ProcessorInterface
{
    public function __construct(private readonly PriceCalculator $calculator)
    {
    }

    public function __invoke(LogRecord $record): LogRecord
    {
        $order = $record->context['order'];
        $total = $this->calculator->total($order['items'], $order['coupon']);
        return $record->with(extra: $record->extra + ['total' => $total]);
    }
}
