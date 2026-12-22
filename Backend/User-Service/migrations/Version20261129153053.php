<?php

declare(strict_types=1);

namespace DoctrineMigrations;

use Doctrine\DBAL\Schema\Schema;
use Doctrine\Migrations\AbstractMigration;

/**
 * Auto-generated Migration: Please modify to your needs!
 */
final class Version20261129153053 extends AbstractMigration
{
    public function getDescription(): string
    {
        return 'Add account profiles, professional approval and JWT revocation.';
    }

    public function up(Schema $schema): void
    {
        // this up() migration is auto-generated, please modify it to your needs
        $this->addSql(<<<'SQL'
            CREATE TABLE revoked_tokens (
                id INT AUTO_INCREMENT NOT NULL,
                jti VARCHAR(64) NOT NULL,
                expires_at DATETIME NOT NULL,
                UNIQUE INDEX UNIQ_646A9DD6C53CF2EA (jti),
                PRIMARY KEY (id)
            ) DEFAULT CHARACTER SET utf8mb4
        SQL);
        $this->addSql(<<<'SQL'
            ALTER TABLE
                users
            ADD
                cin VARCHAR(20) DEFAULT NULL,
            ADD
                birth_date DATE DEFAULT NULL,
            ADD
                address VARCHAR(255) DEFAULT NULL,
            ADD
                specialty VARCHAR(120) DEFAULT NULL,
            ADD
                order_registration_number VARCHAR(100) DEFAULT NULL,
            ADD
                professional_address VARCHAR(255) DEFAULT NULL,
            ADD
                facility_name VARCHAR(255) DEFAULT NULL,
            ADD
                token_version INT DEFAULT 0 NOT NULL,
            ADD
                approval_status VARCHAR(20) DEFAULT 'APPROVED' NOT NULL
        SQL);
        $this->addSql('CREATE UNIQUE INDEX UNIQ_1483A5E9ABE530DA ON users (cin)');
    }

    public function down(Schema $schema): void
    {
        // this down() migration is auto-generated, please modify it to your needs
        $this->addSql('DROP TABLE revoked_tokens');
        $this->addSql('DROP INDEX UNIQ_1483A5E9ABE530DA ON users');
        $this->addSql(<<<'SQL'
            ALTER TABLE
                users
            DROP
                cin,
            DROP
                birth_date,
            DROP
                address,
            DROP
                specialty,
            DROP
                order_registration_number,
            DROP
                professional_address,
            DROP
                facility_name,
            DROP
                token_version,
            DROP
                approval_status
        SQL);
    }
}
