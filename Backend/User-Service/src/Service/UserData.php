<?php

namespace App\Service;

use App\Entity\User;

final class UserData
{
    /**
     * @return array<string, mixed>
     */
    public function serialize(User $user): array
    {
        return [
            'id' => $user->getId(),
            'firstName' => $user->getFirstName(),
            'lastName' => $user->getLastName(),
            'email' => $user->getEmail(),
            'phone' => $user->getPhone(),
            'cin' => $user->getCin(),
            'birthDate' => $user->getBirthDate()?->format('Y-m-d'),
            'address' => $user->getAddress(),
            'specialty' => $user->getSpecialty(),
            'orderRegistrationNumber' => $user->getOrderRegistrationNumber(),
            'professionalAddress' => $user->getProfessionalAddress(),
            'facilityName' => $user->getFacilityName(),
            'roles' => $user->getRoles(),
            'status' => $user->getAccountStatus(),
            'createdAt' => $user->getCreatedAt()?->format(\DateTimeInterface::ATOM),
            'updatedAt' => $user->getUpdatedAt()?->format(\DateTimeInterface::ATOM),
        ];
    }
}
