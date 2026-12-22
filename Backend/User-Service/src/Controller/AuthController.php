<?php

namespace App\Controller;

use App\Entity\RevokedToken;
use App\Entity\User;
use App\Repository\UserRepository;
use App\Service\JwtTokenService;
use App\Service\UserData;
use App\Service\UserRegistrationService;
use Doctrine\ORM\EntityManagerInterface;
use Symfony\Component\HttpFoundation\JsonResponse;
use Symfony\Component\HttpFoundation\Request;
use Symfony\Component\PasswordHasher\Hasher\UserPasswordHasherInterface;
use Symfony\Component\Routing\Attribute\Route;

final class AuthController extends ApiController
{
    #[Route('/api/auth/register/insured', name: 'api_register_insured', methods: ['POST'])]
    public function registerInsured(
        Request $request,
        UserRepository $users,
        UserRegistrationService $registration,
        UserData $userData,
    ): JsonResponse {
        $data = $this->readJson($request);
        if ($data instanceof JsonResponse) {
            return $data;
        }

        $errors = [];
        $input = [
            'firstName' => $this->readString($data, 'firstName', 100, $errors, true),
            'lastName' => $this->readString($data, 'lastName', 100, $errors, true),
            'email' => $this->readString($data, 'email', 180, $errors, true),
            'phone' => $this->readString($data, 'phone', 20, $errors, true),
            'cin' => $this->readString($data, 'cin', 20, $errors, true),
            'birthDate' => $this->birthDate($data, $errors),
            'address' => $this->readString($data, 'address', 255, $errors, true),
            'password' => $this->readString($data, 'password', 4096, $errors, true, false),
        ];

        $this->validateRegistration($input, $errors, $users);
        if ($errors !== []) {
            return $this->validationError($errors);
        }

        $user = $registration->register($input, 'ROLE_INSURED');

        return $this->json(['user' => $userData->serialize($user)], 201);
    }

    #[Route('/api/auth/register/health-professional', name: 'api_register_professional', methods: ['POST'])]
    public function registerHealthProfessional(
        Request $request,
        UserRepository $users,
        UserRegistrationService $registration,
        UserData $userData,
    ): JsonResponse {
        $data = $this->readJson($request);
        if ($data instanceof JsonResponse) {
            return $data;
        }

        $errors = [];
        $input = [
            'firstName' => $this->readString($data, 'firstName', 100, $errors, true),
            'lastName' => $this->readString($data, 'lastName', 100, $errors, true),
            'email' => $this->readString($data, 'email', 180, $errors, true),
            'phone' => $this->readString($data, 'phone', 20, $errors, true),
            'cin' => $this->readString($data, 'cin', 20, $errors, true),
            'specialty' => $this->readString($data, 'specialty', 120, $errors, true),
            'orderRegistrationNumber' => $this->readString($data, 'orderRegistrationNumber', 100, $errors),
            'professionalAddress' => $this->readString($data, 'professionalAddress', 255, $errors, true),
            'facilityName' => $this->readString($data, 'facilityName', 255, $errors),
            'password' => $this->readString($data, 'password', 4096, $errors, true, false),
        ];

        $this->validateRegistration($input, $errors, $users);
        if ($errors !== []) {
            return $this->validationError($errors);
        }

        $user = $registration->register($input, 'ROLE_HEALTH_PROFESSIONAL', true);

        return $this->json(['user' => $userData->serialize($user)], 201);
    }

    #[Route('/api/auth/login', name: 'api_login', methods: ['POST'])]
    public function login(
        Request $request,
        UserRepository $users,
        UserPasswordHasherInterface $passwordHasher,
        JwtTokenService $jwtTokenService,
        UserData $userData,
    ): JsonResponse {
        $data = $this->readJson($request);
        if ($data instanceof JsonResponse) {
            return $data;
        }

        $errors = [];
        $email = $this->readString($data, 'email', 180, $errors, true);
        $password = $this->readString($data, 'password', 4096, $errors, true, false);
        if ($email !== null && !filter_var($email, FILTER_VALIDATE_EMAIL)) {
            $errors['email'] = 'A valid email address is required.';
        }

        if ($errors !== []) {
            return $this->validationError($errors);
        }

        $user = $users->findOneBy(['email' => strtolower($email)]);
        if (!$user instanceof User || !$user->canAuthenticate() || !$passwordHasher->isPasswordValid($user, $password)) {
            return $this->json([
                'error' => 'invalid_credentials',
                'message' => 'The email or password is incorrect, or the account is not active.',
            ], 401);
        }

        $token = $jwtTokenService->issue($user);

        return $this->json([
            'tokenType' => 'Bearer',
            'accessToken' => $token['token'],
            'expiresAt' => $token['expiresAt']->format(\DateTimeInterface::ATOM),
            'user' => $userData->serialize($user),
        ]);
    }

    #[Route('/api/auth/logout', name: 'api_logout', methods: ['POST'])]
    public function logout(Request $request, EntityManagerInterface $entityManager): JsonResponse
    {
        /** @var array<string, mixed> $claims */
        $claims = $request->attributes->get('jwt_claims', []);
        $revokedToken = (new RevokedToken())
            ->setJti($claims['jti'])
            ->setExpiresAt(new \DateTimeImmutable('@'.$claims['exp']));

        $entityManager->persist($revokedToken);
        $entityManager->flush();

        return $this->json(['message' => 'Logged out successfully.']);
    }

    /**
     * @param array<string, mixed> $input
     * @param array<string, string> $errors
     */
    private function validateRegistration(array &$input, array &$errors, UserRepository $users): void
    {
        if (isset($input['email'])) {
            $input['email'] = strtolower($input['email']);
            if (!filter_var($input['email'], FILTER_VALIDATE_EMAIL)) {
                $errors['email'] = 'A valid email address is required.';
            }
        }

        if (isset($input['password']) && strlen($input['password']) < 8) {
            $errors['password'] = 'The password must contain at least 8 characters.';
        }

        foreach (['email' => 'email', 'phone' => 'phone', 'cin' => 'cin'] as $field => $property) {
            if (isset($input[$field]) && $users->findOneBy([$property => $input[$field]]) !== null) {
                $errors[$field] = 'This value is already in use.';
            }
        }
    }

    /**
     * @param array<string, mixed> $data
     * @param array<string, string> $errors
     */
    private function birthDate(array $data, array &$errors): ?\DateTimeImmutable
    {
        $value = $this->readString($data, 'birthDate', 10, $errors, true);
        if ($value === null) {
            return null;
        }

        $date = \DateTimeImmutable::createFromFormat('!Y-m-d', $value);
        $dateErrors = \DateTimeImmutable::getLastErrors();
        if ($date === false
            || ($dateErrors !== false && ($dateErrors['warning_count'] > 0 || $dateErrors['error_count'] > 0))
            || $date->format('Y-m-d') !== $value
            || $date > new \DateTimeImmutable('today')) {
            $errors['birthDate'] = 'A valid date in YYYY-MM-DD format, not in the future, is required.';

            return null;
        }

        return $date;
    }
}
