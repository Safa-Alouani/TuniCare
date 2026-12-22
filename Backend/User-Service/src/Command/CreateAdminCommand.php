<?php

namespace App\Command;

use App\Entity\Role;
use App\Entity\User;
use App\Repository\RoleRepository;
use App\Repository\UserRepository;
use Doctrine\ORM\EntityManagerInterface;
use Symfony\Component\Console\Attribute\AsCommand;
use Symfony\Component\Console\Command\Command;
use Symfony\Component\Console\Input\InputInterface;
use Symfony\Component\Console\Output\OutputInterface;
use Symfony\Component\Console\Style\SymfonyStyle;
use Symfony\Component\PasswordHasher\Hasher\UserPasswordHasherInterface;

#[AsCommand(
    name: 'app:create-admin',
    description: 'Create an administrator account for TuniCare.',
)]
final class CreateAdminCommand extends Command
{
    public function __construct(
        private readonly EntityManagerInterface $entityManager,
        private readonly UserRepository $userRepository,
        private readonly RoleRepository $roleRepository,
        private readonly UserPasswordHasherInterface $passwordHasher,
    ) {
        parent::__construct();
    }

    protected function execute(InputInterface $input, OutputInterface $output): int
    {
        $io = new SymfonyStyle($input, $output);
        $firstName = trim((string) $io->ask('First name'));
        $lastName = trim((string) $io->ask('Last name'));
        $email = strtolower(trim((string) $io->ask('Email')));
        $phone = trim((string) $io->ask('Phone'));
        $password = (string) $io->askHidden('Password');

        if ($firstName === '' || $lastName === '' || !filter_var($email, FILTER_VALIDATE_EMAIL)
            || $phone === '' || strlen($phone) > 20 || strlen($password) < 12) {
            $io->error('Provide valid names, email, phone and a password of at least 12 characters.');

            return Command::INVALID;
        }

        if ($this->userRepository->findOneBy(['email' => $email]) !== null
            || $this->userRepository->findOneBy(['phone' => $phone]) !== null) {
            $io->error('A user with this email or phone already exists.');

            return Command::FAILURE;
        }

        $admin = (new User())
            ->setFirstName($firstName)
            ->setLastName($lastName)
            ->setEmail($email)
            ->setPhone($phone);
        $admin->setPassword($this->passwordHasher->hashPassword($admin, $password));

        $role = $this->roleRepository->findOneBy(['name' => 'ROLE_ADMIN']);
        if (!$role instanceof Role) {
            $role = (new Role())->setName('ROLE_ADMIN');
            $this->entityManager->persist($role);
        }

        $admin->addRole($role);
        $this->entityManager->persist($admin);
        $this->entityManager->flush();

        $io->success(sprintf('Administrator account created for %s.', $email));

        return Command::SUCCESS;
    }
}
