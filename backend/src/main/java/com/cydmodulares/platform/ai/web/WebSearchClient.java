package com.cydmodulares.platform.ai.web;

import java.util.List;

public interface WebSearchClient {

    List<WebResult> buscar(String consulta, int maximo);

    String proveedor();

    boolean configurado();
}
