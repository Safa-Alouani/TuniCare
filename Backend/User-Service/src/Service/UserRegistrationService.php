<?php

namespace App\Service;

use App\Entity\Role;
use App\Entity\User;
use App\Repository\RoleRepository;
use Doctrine\ORM\EntityManagerInterface;
use Symfony\Component\PasswordHasher\Hasher\UserPasswordHasherInterface;

final class UserRegistrationService
{
    public function __construct(
        private readonly EntityManagerInterface $entityManager,
        private readonly RoleRepository $roleRepository,
        private readonly UserPasswordHasherInterface $passwordHasher,
    ) {
    }

    /**
     * @param array<string, mixed> $data
     */
    public function register(array $data, string $roleName, bool $pendingApproval = false): User
    {
        $user = (new User())
            ->setFirstName($data['firstName'])
            ->setLastName($data['lastName'])
            ->setEmail($data['email'])
            ->setPhone($data['phone'])
            ->setCin($data['cin'] ?? null)
            ->setBirthDate($data['birthDate'] ?? null)
            ->setAddress($data['address'] ?? null)
            ->setSpecialty($data['specialty'] ?? null)
            ->setOrderRegistrationNumber($data['orderRegistrationNumber'] ?? null)
            ->setProfessionalAddress($data['professionalAddress'] ?? null)
            ->setFacilityName($data['facilityName'] ?? null)
            ->setApprovalStatus($pendingApproval ? 'PENDING' : 'APPROVED');

        $user->setPassword($this->passwordHasher->hashPassword($user, $data['password']));

        $role = $this->roleRepository->findOneBy(['name' => $roleName]);
        if (!$role instanceof Role) {
            $role = (new Role())->setName($roleName);
            $this->entityManager->persist($role);
        }

        $user->addRole($role);
        $this->entityManager->persist($user);
        $this->entityManager->flush();

        return $user;
    }
}
