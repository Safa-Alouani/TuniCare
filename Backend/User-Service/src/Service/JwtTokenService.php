<?php

namespace App\Service;

use App\Entity\User;
use Firebase\JWT\JWT;
use Firebase\JWT\Key;
use Symfony\Component\DependencyInjection\Attribute\Autowire;

final class JwtTokenService
{
    public function __construct(
        #[Autowire('%env(JWT_SECRET)%')]
        private readonly string $secret,
        #[Autowire('%env(int:JWT_TTL)%')]
        private readonly int $ttl,
    ) {
        if (strlen($this->secret) < 32) {
            throw new \LogicException('JWT_SECRET must contain at least 32 characters.');
        }

        if ($this->ttl < 60) {
            throw new \LogicException('JWT_TTL must be at least 60 seconds.');
        }
    }

    /**
     * @return array{token: string, jti: string, expiresAt: \DateTimeImmutable}
     */
    public function issue(User $user): array
    {
        $now = time();
        $expiresAt = new \DateTimeImmutable('@'.($now + $this->ttl));
        $jti = bin2hex(random_bytes(32));

        return [
            'token' => JWT::encode([
                'sub' => $user->getUserIdentifier(),
                'iat' => $now,
                'exp' => $now + $this->ttl,
                'jti' => $jti,
                'ver' => $user->getTokenVersion(),
            ], $this->secret, 'HS256'),
            'jti' => $jti,
            'expiresAt' => $expiresAt,
        ];
    }

    /**
     * @return array<string, mixed>
     */
    public function decode(string $token): array
    {
        return (array) JWT::decode($token, new Key($this->secret, 'HS256'));
    }
}
