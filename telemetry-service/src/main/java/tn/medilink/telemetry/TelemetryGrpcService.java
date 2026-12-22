package tn.medilink.telemetry;

import io.grpc.stub.StreamObserver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tn.medilink.telemetry.grpc.Ack;
import tn.medilink.telemetry.grpc.Alert;
import tn.medilink.telemetry.grpc.Filter;
import tn.medilink.telemetry.grpc.TelemetryServiceGrpc;
import tn.medilink.telemetry.grpc.VitalSign;

public class TelemetryGrpcService extends TelemetryServiceGrpc.TelemetryServiceImplBase {
    private static final Logger log = LoggerFactory.getLogger(TelemetryGrpcService.class);
    private final AlertBroker broker;

    public TelemetryGrpcService(AlertBroker broker) {
        this.broker = broker;
    }

    @Override
    public StreamObserver<VitalSign> streamVitals(StreamObserver<Ack> responseObserver) {
        return new StreamObserver<VitalSign>() {
            int received = 0;
            int alerts = 0;

            @Override
            public void onNext(VitalSign v) {
                received++;
                alerts += broker.evaluate(v);
            }

            @Override
            public void onError(Throwable t) {
                log.info("Flux capteur interrompu: {}", t.getMessage());
            }

            @Override
            public void onCompleted() {
                responseObserver.onNext(Ack.newBuilder().setReceived(received).setAlertsRaised(alerts).build());
                responseObserver.onCompleted();
            }
        };
    }

    @Override
    public void subscribeAlerts(Filter request, StreamObserver<Alert> responseObserver) {
        broker.subscribe(responseObserver); // le flux reste ouvert
    }
}
