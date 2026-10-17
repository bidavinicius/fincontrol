package br.com.fincontrol.investment;

import br.com.fincontrol.shared.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class InvestmentService {
    private final InvestmentRepository repository;

    public InvestmentService(InvestmentRepository repository) { this.repository = repository; }

    @Transactional(readOnly = true)
    public List<InvestmentResponse> list() {
        return repository.findAll().stream().sorted(Comparator.comparing(Investment::getName))
                .map(InvestmentResponse::from).toList();
    }

    @Transactional
    public InvestmentResponse create(InvestmentRequest request) {
        return InvestmentResponse.from(repository.save(new Investment(request)));
    }

    @Transactional
    public InvestmentResponse update(UUID id, InvestmentRequest request) {
        Investment investment = find(id);
        ensureManual(investment);
        investment.update(request);
        return InvestmentResponse.from(investment);
    }

    @Transactional
    public void delete(UUID id) {
        Investment investment = find(id);
        ensureManual(investment);
        repository.delete(investment);
    }

    private Investment find(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Investimento não encontrado"));
    }

    private void ensureManual(Investment investment) {
        if ("PLUGGY".equals(investment.getSource())) {
            throw new IllegalArgumentException("Posições do Meu Pluggy são atualizadas pela sincronização.");
        }
    }
}
