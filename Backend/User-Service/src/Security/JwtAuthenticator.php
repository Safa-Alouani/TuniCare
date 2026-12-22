<?php

namespace App\Security;

use App\Entity\User;
use App\Repository\RevokedTokenRepository;
use App\Repository\UserRepository;
use App\Service\JwtTokenService;
use Symfony\Component\HttpFoundation\JsonResponse;
use Symfony\Component\HttpFoundation\Request;
use Symfony\Component\HttpFoundation\Response;
use Symfony\Component\Security\Core\Authentication\Token\TokenInterface;
use Symfony\Component\Security\Core\Exception\CustomUserMessageAuthenticationException;
use Symfony\Component\Security\Core\Exception\AuthenticationException;
use Symfony\Component\Security\Http\Authenticator\AbstractAuthenticator;
use Symfony\Component\Security\Http\Authenticator\Passport\Badge\UserBadge;
use Symfony\Component\Security\Http\Authenticator\Passport\SelfValidatingPassport;
use Symfony\Component\Security\Http\Authenticator\Passport\Passport;
use Symfony\Component\Security\Http\EntryPoint\AuthenticationEntryPointInterface;

final class JwtAuthenticator extends AbstractAuthenticator implements AuthenticationEntryPointInterface
{
    public function __construct(
        private readonly JwtTokenService $jwtTokenService,
        private readonly UserRepository $userRepository,
        private readonly RevokedTokenRepository $revokedTokenRepository,
    ) {
    }

    public function supports(Request $request): ?bool
    {
        return preg_match('/^Bearer\s+\S+$/i', (string) $request->headers->get('Authorization')) === 1;
    }

    public function authenticate(Request $request): Passport
    {
        $authorization = (string) $request->headers->get('Authorization');
        preg_match('/^Bearer\s+(\S+)$/i', $authorization, $matches);

        try {
            $claims = $this->jwtTokenService->decode($matches[1]);
        } catch (\UnexpectedValueException|\DomainException|\InvalidArgumentException $exception) {
            throw new CustomUserMessageAuthenticationException('Invalid or expired access token.', 0, $exception);
        }

        if (!isset($claims['sub'], $claims['jti'], $claims['exp'], $claims['iat'], $claims['ver'])
            || !is_string($claims['sub'])
            || !is_string($claims['jti'])
            || !is_int($claims['exp'])
            || !is_int($claims['iat'])
            || !is_int($claims['ver'])) {
            throw new CustomUserMessageAuthenticationException('Invalid access token.');
        }

        if ($this->revokedTokenRepository->findOneBy(['jti' => $claims['jti']]) !== null) {
            throw new CustomUserMessageAuthenticationException('Invalid or expired access token.');
        }

        $user = $this->userRepository->findOneBy(['email' => $claims['sub']]);
        if (!$user instanceof User || !$user->canAuthenticate() || $claims['ver'] !== $user->getTokenVersion()) {
            throw new CustomUserMessageAuthenticationException('Invalid or inactive account.');
        }

        $request->attributes->set('jwt_claims', $claims);

        return new SelfValidatingPassport(new UserBadge($user->getUserIdentifier(), static fn (): User => $user));
    }

    public function onAuthenticationSuccess(Request $request, TokenInterface $token, string $firewallName): ?Response
    {
        return null;
    }

    public function onAuthenticationFailure(Request $request, AuthenticationException $exception): ?Response
    {
        return new JsonResponse([
            'error' => 'unauthorized',
            'message' => 'A valid access token is required.',
        ], Response::HTTP_UNAUTHORIZED);
    }

    public function start(Request $request, ?AuthenticationException $authException = null): Response
    {
        return new JsonResponse([
            'error' => 'unauthorized',
            'message' => 'A valid access token is required.',
        ], Response::HTTP_UNAUTHORIZED);
    }
}
