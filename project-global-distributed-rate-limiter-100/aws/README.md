# Future AWS EC2 setup

No AWS resource is created by this repository. For a later deployment, build and verify the container images locally, then provision EC2 and networking in each chosen region using your own AWS account and secret-management process. Never commit credentials or `.env` files. Use a load balancer per region and private network access to MySQL and Redis. Global quota consistency must be tested before multi-region traffic is enabled.
