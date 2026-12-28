# Event contracts

One example message per event that travels through Kafka. The sender's test checks that it still produces exactly this. The receiver's test checks that it still understands it. A change that would break another service therefore fails a build before it is released.
