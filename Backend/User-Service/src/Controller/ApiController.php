<?php

namespace App\Controller;

use Symfony\Bundle\FrameworkBundle\Controller\AbstractController;
use Symfony\Component\HttpFoundation\JsonResponse;
use Symfony\Component\HttpFoundation\Request;

abstract class ApiController extends AbstractController
{
    /**
     * @return array<string, mixed>|JsonResponse
     */
    protected function readJson(Request $request): array|JsonResponse
    {
        $content = $request->getContent();
        $data = json_decode($content, true);

        if (trim($content) === '' || json_last_error() !== JSON_ERROR_NONE || !is_array($data)) {
            return $this->json(['error' => 'invalid_json', 'message' => 'A JSON object is required.'], 400);
        }

        return $data;
    }

    /**
     * @param array<string, mixed> $data
     * @param array<string, string> $errors
     */
    protected function readString(
        array $data,
        string $field,
        int $maxLength,
        array &$errors,
        bool $required = false,
        bool $trim = true,
    ): ?string {
        if (!array_key_exists($field, $data)) {
            if ($required) {
                $errors[$field] = 'This field is required.';
            }

            return null;
        }

        if (!is_string($data[$field])) {
            $errors[$field] = 'This field must be a string.';

            return null;
        }

        $value = $trim ? trim($data[$field]) : $data[$field];
        if ($required && trim($value) === '') {
            $errors[$field] = 'This field is required.';

            return null;
        }

        if (mb_strlen($value) > $maxLength) {
            $errors[$field] = sprintf('This field must not exceed %d characters.', $maxLength);

            return null;
        }

        return $value === '' ? null : $value;
    }

    /**
     * @param array<string, string> $errors
     */
    protected function validationError(array $errors): JsonResponse
    {
        return $this->json([
            'error' => 'validation_failed',
            'details' => $errors,
        ], 422);
    }
}
