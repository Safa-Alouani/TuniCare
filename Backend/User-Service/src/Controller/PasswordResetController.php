<?php

namespace App\Controller;

use App\Entity\PasswordResetToken;
use App\Entity\User;
use App\Repository\PasswordResetTokenRepository;
use App\Repository\UserRepository;
use Doctrine\ORM\EntityManagerInterface;
use Symfony\Component\DependencyInjection\Attribute\Autowire;
use Symfony\Component\HttpFoundation\JsonResponse;
use Symfony\Component\HttpFoundation\Request;
use Symfony\Component\Mailer\Exception\TransportExceptionInterface;
use Symfony\Component\Mailer\MailerInterface;
use Symfony\Component\Mime\Email;
use Symfony\Component\PasswordHasher\Hasher\UserPasswordHasherInterface;
use Symfony\Component\Routing\Attribute\Route;

final class PasswordResetController extends ApiController
{
    public function __construct(
        #[Autowire('%env(MAILER_FROM)%')]
        private readonly string $mailerFrom,
    ) {
    }

    #[Route('/api/auth/password/forgot', name: 'api_password_forgot', methods: ['POST'])]
    public function forgot(
        Request $request,
        UserRepository $users,
        PasswordResetTokenRepository $tokens,
        EntityManagerInterface $entityManager,
        MailerInterface $mailer,
    ): JsonResponse {
        $data = $this->readJson($request);
        if ($data instanceof JsonResponse) {
            return $data;
        }

        $errors = [];
        $emailAddress = $this->readString($data, 'email', 180, $errors, true);
        if ($emailAddress !== null && !filter_var($emailAddress, FILTER_VALIDATE_EMAIL)) {
            $errors['email'] = 'A valid email address is required.';
        }
        if ($errors !== []) {
            return $this->validationError($errors);
        }

        $user = $users->findOneBy(['email' => strtolower($emailAddress)]);
        if ($user instanceof User) {
            foreach ($tokens->findBy(['user' => $user, 'used' => false]) as $oldToken) {
                $oldToken->setUsed(true);
            }

            $plainToken = bin2hex(random_bytes(32));
            $resetToken = (new PasswordResetToken())
                ->setToken(hash('sha256', $plainToken))
                ->setUser($user)
                ->setExpiresAt(new \DateTimeImmutable('+1 hour'));

            $entityManager->persist($resetToken);
            $entityManager->flush();

            $email = (new Email())
                ->from($this->mailerFrom)
                ->to($user->getEmail())
                ->subject('TuniCare - Réinitialisation du mot de passe')
                ->text("Votre code de réinitialisation est : {$plainToken}\n\nCe code expire dans une heure. Si vous n'êtes pas à l'origine de cette demande, ignorez cet e-mail.");

            try {
                $mailer->send($email);
            } catch (TransportExceptionInterface) {
                $resetToken->setUsed(true);
                $entityManager->flush();

                return $this->json([
                    'error' => 'email_delivery_failed',
                    'message' => 'The reset email could not be sent. Check the SMTP configuration and try again.',
                ], 502);
            }
        }

        return $this->json([
            'message' => 'If an account exists for this address, a reset email will be sent.',
        ], 202);
    }

    #[Route('/api/auth/password/reset', name: 'api_password_reset', methods: ['POST'])]
    public function reset(
        Request $request,
        PasswordResetTokenRepository $tokens,
        UserPasswordHasherInterface $passwordHasher,
        EntityManagerInterface $entityManager,
    ): JsonResponse {
        $data = $this->readJson($request);
        if ($data instanceof JsonResponse) {
            return $data;
        }

        $errors = [];
        $token = $this->readString($data, 'token', 128, $errors, true);
        $newPassword = $this->readString($data, 'newPassword', 4096, $errors, true, false);
        if ($newPassword !== null && strlen($newPassword) < 8) {
            $errors['newPassword'] = 'The password must contain at least 8 characters.';
        }
        if ($errors !== []) {
            return $this->validationError($errors);
        }

        $resetToken = $tokens->findValid(hash('sha256', $token), new \DateTimeImmutable());
        if (!$resetToken instanceof PasswordResetToken || !$resetToken->getUser() instanceof User) {
            return $this->json([
                'error' => 'invalid_reset_token',
                'message' => 'The reset token is invalid or expired.',
            ], 400);
        }

        $user = $resetToken->getUser();
        $user->setPassword($passwordHasher->hashPassword($user, $newPassword));
        $resetToken->setUsed(true);
        $entityManager->flush();

        return $this->json(['message' => 'Password reset successfully.']);
    }
}
