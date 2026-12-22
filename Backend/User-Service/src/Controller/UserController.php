<?php

namespace App\Controller;

use App\Entity\User;
use App\Repository\UserRepository;
use App\Service\UserData;
use App\Service\UserRegistrationService;
use Doctrine\ORM\EntityManagerInterface;
use Symfony\Component\HttpFoundation\JsonResponse;
use Symfony\Component\HttpFoundation\Request;
use Symfony\Component\PasswordHasher\Hasher\UserPasswordHasherInterface;
use Symfony\Component\Routing\Attribute\Route;

final class UserController extends ApiController
{
    #[Route('/api/users/me', name: 'api_profile_show', methods: ['GET'])]
    public function showProfile(UserData $userData): JsonResponse
    {
        return $this->json(['user' => $userData->serialize($this->currentUser())]);
    }

    #[Route('/api/users/me', name: 'api_profile_update', methods: ['PATCH'])]
    public function updateProfile(
        Request $request,
        UserRepository $users,
        EntityManagerInterface $entityManager,
        UserData $userData,
    ): JsonResponse {
        $data = $this->readJson($request);
        if ($data instanceof JsonResponse) {
            return $data;
        }

        $user = $this->currentUser();
        $allowedFields = ['firstName', 'lastName', 'email', 'phone'];
        if (in_array('ROLE_INSURED', $user->getRoles(), true)) {
            $allowedFields = array_merge($allowedFields, ['cin', 'birthDate', 'address']);
        } elseif (in_array('ROLE_HEALTH_PROFESSIONAL', $user->getRoles(), true)) {
            $allowedFields = array_merge($allowedFields, [
                'cin',
                'specialty',
                'orderRegistrationNumber',
                'professionalAddress',
                'facilityName',
            ]);
        }

        $errors = [];
        foreach (array_keys($data) as $field) {
            if (!in_array($field, $allowedFields, true)) {
                $errors[$field] = 'This field cannot be updated.';
            }
        }

        $limits = [
            'firstName' => 100,
            'lastName' => 100,
            'email' => 180,
            'phone' => 20,
            'cin' => 20,
            'address' => 255,
            'specialty' => 120,
            'orderRegistrationNumber' => 100,
            'professionalAddress' => 255,
            'facilityName' => 255,
        ];
        $updates = [];
        foreach ($limits as $field => $limit) {
            if (array_key_exists($field, $data)) {
                $updates[$field] = $this->readString($data, $field, $limit, $errors, true);
            }
        }

        if (array_key_exists('birthDate', $data)) {
            $date = $this->readString($data, 'birthDate', 10, $errors, true);
            if ($date !== null) {
                $birthDate = \DateTimeImmutable::createFromFormat('!Y-m-d', $date);
                $dateErrors = \DateTimeImmutable::getLastErrors();
                if ($birthDate === false
                    || ($dateErrors !== false && ($dateErrors['warning_count'] > 0 || $dateErrors['error_count'] > 0))
                    || $birthDate->format('Y-m-d') !== $date
                    || $birthDate > new \DateTimeImmutable('today')) {
                    $errors['birthDate'] = 'A valid date in YYYY-MM-DD format, not in the future, is required.';
                } else {
                    $updates['birthDate'] = $birthDate;
                }
            }
        }

        if (isset($updates['email']) && !filter_var($updates['email'], FILTER_VALIDATE_EMAIL)) {
            $errors['email'] = 'A valid email address is required.';
        }
        if (isset($updates['email'])) {
            $updates['email'] = strtolower($updates['email']);
        }

        foreach (['email' => 'email', 'phone' => 'phone', 'cin' => 'cin'] as $field => $property) {
            if (isset($updates[$field])) {
                $otherUser = $users->findOneBy([$property => $updates[$field]]);
                if ($otherUser !== null && $otherUser->getId() !== $user->getId()) {
                    $errors[$field] = 'This value is already in use.';
                }
            }
        }

        if ($errors !== []) {
            return $this->validationError($errors);
        }

        foreach ($updates as $field => $value) {
            match ($field) {
                'firstName' => $user->setFirstName($value),
                'lastName' => $user->setLastName($value),
                'email' => $user->setEmail($value),
                'phone' => $user->setPhone($value),
                'cin' => $user->setCin($value),
                'birthDate' => $user->setBirthDate($value),
                'address' => $user->setAddress($value),
                'specialty' => $user->setSpecialty($value),
                'orderRegistrationNumber' => $user->setOrderRegistrationNumber($value),
                'professionalAddress' => $user->setProfessionalAddress($value),
                'facilityName' => $user->setFacilityName($value),
                default => null,
            };
        }

        $entityManager->flush();

        return $this->json(['user' => $userData->serialize($user)]);
    }

    #[Route('/api/users/me/password', name: 'api_password_change', methods: ['PUT'])]
    public function changePassword(
        Request $request,
        UserPasswordHasherInterface $passwordHasher,
        EntityManagerInterface $entityManager,
    ): JsonResponse {
        $data = $this->readJson($request);
        if ($data instanceof JsonResponse) {
            return $data;
        }

        $errors = [];
        $currentPassword = $this->readString($data, 'currentPassword', 4096, $errors, true, false);
        $newPassword = $this->readString($data, 'newPassword', 4096, $errors, true, false);
        if ($newPassword !== null && strlen($newPassword) < 8) {
            $errors['newPassword'] = 'The password must contain at least 8 characters.';
        }

        if ($errors !== []) {
            return $this->validationError($errors);
        }

        $user = $this->currentUser();
        if (!$passwordHasher->isPasswordValid($user, $currentPassword)) {
            return $this->json(['error' => 'invalid_password', 'message' => 'The current password is incorrect.'], 400);
        }

        $user->setPassword($passwordHasher->hashPassword($user, $newPassword));
        $entityManager->flush();

        return $this->json(['message' => 'Password changed successfully.']);
    }

    #[Route('/api/admin/agents', name: 'api_admin_agent_create', methods: ['POST'])]
    public function createAdministrativeAgent(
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
            'password' => $this->readString($data, 'password', 4096, $errors, true, false),
        ];

        if (isset($input['email']) && !filter_var($input['email'], FILTER_VALIDATE_EMAIL)) {
            $errors['email'] = 'A valid email address is required.';
        }
        if (isset($input['email'])) {
            $input['email'] = strtolower($input['email']);
        }
        if (isset($input['password']) && strlen($input['password']) < 8) {
            $errors['password'] = 'The password must contain at least 8 characters.';
        }
        foreach (['email' => 'email', 'phone' => 'phone'] as $field => $property) {
            if (isset($input[$field]) && $users->findOneBy([$property => $input[$field]]) !== null) {
                $errors[$field] = 'This value is already in use.';
            }
        }

        if ($errors !== []) {
            return $this->validationError($errors);
        }

        $agent = $registration->register($input, 'ROLE_ADMINISTRATIVE_AGENT');

        return $this->json(['user' => $userData->serialize($agent)], 201);
    }

    #[Route('/api/admin/users', name: 'api_admin_user_list', methods: ['GET'])]
    public function listUsers(UserRepository $users, UserData $userData): JsonResponse
    {
        return $this->json([
            'users' => array_map(
                static fn (User $user): array => $userData->serialize($user),
                $users->findBy([], ['id' => 'DESC'], 100),
            ),
        ]);
    }

    #[Route('/api/admin/users/{id}/status', name: 'api_admin_user_status', methods: ['PATCH'])]
    public function updateAccountStatus(
        int $id,
        Request $request,
        UserRepository $users,
        EntityManagerInterface $entityManager,
        UserData $userData,
    ): JsonResponse {
        $data = $this->readJson($request);
        if ($data instanceof JsonResponse) {
            return $data;
        }

        if (!isset($data['active']) || !is_bool($data['active'])) {
            return $this->validationError(['active' => 'A boolean value is required.']);
        }

        $user = $users->find($id);
        if (!$user instanceof User) {
            return $this->json(['error' => 'not_found', 'message' => 'User not found.'], 404);
        }

        $user->setIsActive($data['active']);
        if ($data['active'] && $user->getApprovalStatus() === 'PENDING') {
            $user->setApprovalStatus('APPROVED');
        }

        $entityManager->flush();

        return $this->json(['user' => $userData->serialize($user)]);
    }

    #[Route('/api/admin/health-professionals/pending', name: 'api_admin_pending_professionals', methods: ['GET'])]
    public function listPendingProfessionals(UserRepository $users, UserData $userData): JsonResponse
    {
        $pendingUsers = $users->createQueryBuilder('u')
            ->innerJoin('u.roles', 'r')
            ->andWhere('r.name = :role')
            ->andWhere('u.approvalStatus = :status')
            ->setParameter('role', 'ROLE_HEALTH_PROFESSIONAL')
            ->setParameter('status', 'PENDING')
            ->orderBy('u.id', 'ASC')
            ->getQuery()
            ->getResult();

        return $this->json([
            'users' => array_map(
                static fn (User $user): array => $userData->serialize($user),
                $pendingUsers,
            ),
        ]);
    }

    private function currentUser(): User
    {
        $user = $this->getUser();
        if (!$user instanceof User) {
            throw $this->createAccessDeniedException();
        }

        return $user;
    }
}
