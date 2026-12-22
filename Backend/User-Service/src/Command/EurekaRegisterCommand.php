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
    public function __construct(private HttpClientInterface $http)
    {
        parent::__construct();
    }

    protected function execute(InputInterface $input, OutputInterface $output): int
    {
        $url = ($_ENV['EUREKA_URL'] ?? 'http://localhost:8761/eureka') . '/apps/USER-SERVICE';
        $id = 'user-service:8000';
        $instance = ['instance' => [
            'instanceId' => $id,
            'app' => 'USER-SERVICE',
            'hostName' => 'localhost',
            'ipAddr' => '127.0.0.1',
            'status' => 'UP',
            'port' => ['$' => 8000, '@enabled' => 'true'],
            'vipAddress' => 'user-service',
            'dataCenterInfo' => [
                '@class' => 'com.netflix.appinfo.InstanceInfo$DefaultDataCenterInfo',
                'name' => 'MyOwn',
            ],
        ]];
        $registered = false;

        while (true) {
            try {
                if (!$registered) {
                    $code = $this->http->request('POST', $url, ['json' => $instance])->getStatusCode();
                    $registered = $code === 204;
                    $output->writeln("Enregistrement: $code");
                } else {
                    $code = $this->http->request('PUT', "$url/$id")->getStatusCode();
                    $registered = $code !== 404;
                    $output->writeln("Heartbeat: $code");
                }
            } catch (\Exception $e) {
                $registered = false;
                $output->writeln('Eureka injoignable: ' . $e->getMessage());
            }
            sleep(30);
        }
    }
}
