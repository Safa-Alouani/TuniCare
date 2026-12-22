<?php
namespace App\Command;

use Symfony\Component\Console\Attribute\AsCommand;
use Symfony\Component\Console\Command\Command;
use Symfony\Component\Console\Input\InputInterface;
use Symfony\Component\Console\Output\OutputInterface;
use Symfony\Contracts\HttpClient\HttpClientInterface;

#[AsCommand(name: 'app:eureka')]
class EurekaRegisterCommand extends Command
{
    public function __construct(
        private HttpClientInterface $http
    ) {
        parent::__construct();
    }

    protected function execute(
        InputInterface $input,
        OutputInterface $output
    ): int {
        $baseUrl = rtrim(
            $_ENV['EUREKA_URL'] ?? 'http://localhost:8761/eureka',
            '/'
        );

        $appUrl = $baseUrl . '/apps/USER-SERVICE';
        $instanceId = '127.0.0.1:8000';

        $instance = [
            'instance' => [
                'instanceId' => $instanceId,
                'app' => 'USER-SERVICE',
                'hostName' => '127.0.0.1',
                'ipAddr' => '127.0.0.1',
                'status' => 'UP',
                'port' => [
                    '$' => 8000,
                    '@enabled' => 'true'
                ],
                'vipAddress' => 'USER-SERVICE',
                'dataCenterInfo' => [
                    '@class' =>
                    'com.netflix.appinfo.InstanceInfo$DefaultDataCenterInfo',
                    'name' => 'MyOwn'
                ]
            ]
        ];

        $registered = false;

        while (true) {
            try {
                if (!$registered) {
                    $response = $this->http->request(
                        'POST',
                        $appUrl,
                        [
                            'json' => $instance,
                            'headers' => [
                                'Accept' => 'application/json'
                            ]
                        ]
                    );

                    $code = $response->getStatusCode();
                    $registered = $code === 204;

                    $output->writeln(
                        "Enregistrement Eureka: HTTP $code"
                    );
                } else {
                    $response = $this->http->request(
                        'PUT',
                        $appUrl . '/' . rawurlencode($instanceId)
                    );

                    $code = $response->getStatusCode();

                    if ($code === 404) {
                        $registered = false;
                    }

                    $output->writeln(
                        "Heartbeat Eureka: HTTP $code"
                    );
                }
            } catch (\Throwable $e) {
                $registered = false;

                $output->writeln(
                    '<error>Eureka injoignable: ' .
                    $e->getMessage() .
                    '</error>'
                );
            }

            sleep(30);
        }
    }
}
